const express    = require('express');
const bcrypt     = require('bcryptjs');
const jwt        = require('jsonwebtoken');
const { getConnection } = require('../config/db');
const { authMiddleware } = require('../middleware/auth');
const router = express.Router();

router.post('/login', async (req, res) => {
    const { username, password } = req.body;
    if (!username || !password) {
        return res.status(400).json({ error: 'username et password requis' });
    }

    let conn;
    try {
        conn = await getConnection();
        const result = await conn.execute(
            `SELECT user_id, username, password_hash, full_name, role, phone, profile_photo
             FROM users
             WHERE username = :username AND is_active = 1`,
            { username },
            { outFormat: require('oracledb').OUT_FORMAT_OBJECT }
        );

        if (result.rows.length === 0) {
            return res.status(401).json({ error: 'Identifiants incorrects' });
        }

        const user = result.rows[0];
        const validPassword = await bcrypt.compare(password, user.PASSWORD_HASH);
        if (!validPassword) {
            return res.status(401).json({ error: 'Identifiants incorrects' });
        }

        const token = jwt.sign(
            { user_id: user.USER_ID, username: user.USERNAME, role: user.ROLE },
            process.env.JWT_SECRET,
            { expiresIn: process.env.JWT_EXPIRES_IN }
        );

        res.json({
            token,
            user: {
                user_id:      user.USER_ID,
                username:     user.USERNAME,
                full_name:    user.FULL_NAME,
                role:         user.ROLE,
                phone:        user.PHONE,
                profile_photo: user.PROFILE_PHOTO
            }
        });
    } catch (err) {
        console.error(err);
        res.status(500).json({ error: 'Erreur serveur' });
    } finally {
        if (conn) await conn.close();
    }
});

router.get('/controller', authMiddleware, async (req, res) => {
    let conn;
    try {
        conn = await getConnection();
        const result = await conn.execute(
            `SELECT user_id, full_name, phone FROM users
             WHERE role = 'CONTROLLER' AND is_active = 1
             AND ROWNUM = 1`,
            {},
            { outFormat: require('oracledb').OUT_FORMAT_OBJECT }
        );
        if (result.rows.length === 0) {
            return res.status(404).json({ error: 'Aucun contrôleur' });
        }
        const r = result.rows[0];
        res.json({
            user_id:   r.USER_ID,
            full_name: r.FULL_NAME,
            phone:     r.PHONE
        });
    } catch (err) {
        console.error(err);
        res.status(500).json({ error: 'Erreur serveur' });
    } finally {
        if (conn) await conn.close();
    }
});

router.post('/change-password', authMiddleware, async (req, res) => {
    const { old_password, new_password } = req.body;

    if (!old_password || !new_password) {
        return res.status(400).json({ error: 'Champs requis' });
    }
    if (new_password.length < 6) {
        return res.status(400).json({ error: 'Mot de passe trop court (min 6)' });
    }

    let conn;
    try {
        conn = await getConnection();

        const result = await conn.execute(
            `SELECT password_hash FROM users WHERE user_id = :user_id`,
            { user_id: req.user.user_id },
            { outFormat: require('oracledb').OUT_FORMAT_OBJECT }
        );

        if (result.rows.length === 0) {
            return res.status(404).json({ error: 'Utilisateur non trouvé' });
        }

        const valid = await bcrypt.compare(
            old_password, result.rows[0].PASSWORD_HASH
        );
        if (!valid) {
            return res.status(401).json({ error: 'Ancien mot de passe incorrect' });
        }

        const newHash = await bcrypt.hash(new_password, 10);

        await conn.execute(
            `UPDATE users SET password_hash = :new_hash WHERE user_id = :user_id`,
            { new_hash: newHash, user_id: req.user.user_id },
            { autoCommit: true }
        );

        res.json({ message: 'Mot de passe changé avec succès' });

    } catch (err) {
        console.error(err);
        res.status(500).json({ error: 'Erreur serveur' });
    } finally {
        if (conn) await conn.close();
    }
});

module.exports = router;
