const express  = require('express');
const oracledb = require('oracledb');
const { getConnection } = require('../config/db');
const { authMiddleware, requireRole } = require('../middleware/auth');
const router = express.Router();

router.post('/', authMiddleware, requireRole('DELIVERER'), async (req, res) => {
    const { delivery_id, alert_type, description, latitude, longitude, location_name } = req.body;

    if (!alert_type) {
        return res.status(400).json({ error: 'alert_type requis' });
    }

    let conn;
    try {
        conn = await getConnection();
        const result = await conn.execute(
            `INSERT INTO emergency_alerts
                (deliverer_id, delivery_id, alert_type, description, latitude, longitude, location_name)
             VALUES
                (:deliverer_id, :delivery_id, :alert_type, :description, :latitude, :longitude, :location_name)
             RETURNING alert_id, sent_at INTO :alert_id, :sent_at`,
            {
                deliverer_id:  req.user.user_id,
                delivery_id:   delivery_id || null,
                alert_type:    alert_type,
                description:   description || null,
                latitude:      latitude    || null,
                longitude:     longitude   || null,
                location_name: location_name || null,
                alert_id: { dir: oracledb.BIND_OUT, type: oracledb.NUMBER },
                sent_at:  { dir: oracledb.BIND_OUT, type: oracledb.DATE }
            },
            { autoCommit: true }
        );

        res.status(201).json({
            alert_id:   result.outBinds.alert_id[0],
            message:    'Alerte envoyee au controleur',
            sent_at:    result.outBinds.sent_at[0]
        });
    } catch (err) {
        console.error(err);
        res.status(500).json({ error: 'Erreur serveur' });
    } finally {
        if (conn) await conn.close();
    }
});

router.get('/mine', authMiddleware, requireRole('DELIVERER'), async (req, res) => {
    let conn;
    try {
        conn = await getConnection();
        const result = await conn.execute(
            `SELECT alert_id, alert_type, description, sent_at, is_resolved
             FROM emergency_alerts
             WHERE deliverer_id = :deliverer_id
             ORDER BY sent_at ASC`,
            { deliverer_id: req.user.user_id },
            { outFormat: oracledb.OUT_FORMAT_OBJECT }
        );
        res.json(result.rows.map(r => ({
            alert_id:    r.ALERT_ID,
            alert_type:  r.ALERT_TYPE,
            description: r.DESCRIPTION,
            sent_at:     r.SENT_AT,
            is_resolved: r.IS_RESOLVED
        })));
    } catch (err) {
        console.error(err);
        res.status(500).json({ error: 'Erreur serveur' });
    } finally {
        if (conn) await conn.close();
    }
});

router.get('/user/:userId', authMiddleware, requireRole('CONTROLLER'), async (req, res) => {
    let conn;
    try {
        conn = await getConnection();
        const result = await conn.execute(
            `SELECT alert_id, alert_type, description, sent_at, is_resolved
             FROM emergency_alerts
             WHERE deliverer_id = :deliverer_id
             ORDER BY sent_at ASC`,
            { deliverer_id: parseInt(req.params.userId) },
            { outFormat: oracledb.OUT_FORMAT_OBJECT }
        );
        res.json(result.rows.map(r => ({
            alert_id:    r.ALERT_ID,
            alert_type:  r.ALERT_TYPE,
            description: r.DESCRIPTION,
            sent_at:     r.SENT_AT,
            is_resolved: r.IS_RESOLVED
        })));
    } catch (err) {
        console.error(err);
        res.status(500).json({ error: 'Erreur serveur' });
    } finally {
        if (conn) await conn.close();
    }
});

router.get('/', authMiddleware, requireRole('CONTROLLER'), async (req, res) => {
    let conn;
    try {
        conn = await getConnection();
        const result = await conn.execute(
            `SELECT
                a.alert_id, a.alert_type, a.description, a.location_name,
                a.latitude, a.longitude, a.is_resolved, a.sent_at,
                u.full_name AS deliverer_name, u.phone AS deliverer_phone,
                d.order_number
             FROM emergency_alerts a
             JOIN users u ON u.user_id = a.deliverer_id
             LEFT JOIN deliveries d ON d.delivery_id = a.delivery_id
             WHERE a.is_resolved = 0
             ORDER BY a.sent_at DESC`,
            {},
            { outFormat: oracledb.OUT_FORMAT_OBJECT }
        );

        res.json(result.rows.map(r => ({
            alert_id:        r.ALERT_ID,
            alert_type:      r.ALERT_TYPE,
            description:     r.DESCRIPTION,
            location_name:   r.LOCATION_NAME,
            latitude:        r.LATITUDE,
            longitude:       r.LONGITUDE,
            is_resolved:     r.IS_RESOLVED,
            sent_at:         r.SENT_AT,
            order_number:    r.ORDER_NUMBER,
            deliverer: {
                name:  r.DELIVERER_NAME,
                phone: r.DELIVERER_PHONE
            }
        })));
    } catch (err) {
        console.error(err);
        res.status(500).json({ error: 'Erreur serveur' });
    } finally {
        if (conn) await conn.close();
    }
});

router.patch('/:id/resolve', authMiddleware, requireRole('CONTROLLER'), async (req, res) => {
    let conn;
    try {
        conn = await getConnection();
        await conn.execute(
            `UPDATE emergency_alerts
             SET is_resolved = 1, resolved_at = SYSDATE
             WHERE alert_id = :id`,
            { id: parseInt(req.params.id) },
            { autoCommit: true }
        );
        res.json({ message: 'Alerte resolue' });
    } catch (err) {
        console.error(err);
        res.status(500).json({ error: 'Erreur serveur' });
    } finally {
        if (conn) await conn.close();
    }
});

module.exports = router;
