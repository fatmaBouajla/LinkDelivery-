const express  = require('express');
const oracledb = require('oracledb');
const { getConnection } = require('../config/db');
const { authMiddleware } = require('../middleware/auth');
const router = express.Router();

router.get('/conversations', authMiddleware, async (req, res) => {
    let conn;
    try {
        conn = await getConnection();

        const result = await conn.execute(
            `SELECT DISTINCT
                u.user_id, u.full_name, u.role
             FROM users u
             WHERE u.user_id != :a AND u.is_active = 1`,
            { a: req.user.user_id },
            { outFormat: oracledb.OUT_FORMAT_OBJECT }
        );

        const conversations = [];
        for (const row of result.rows) {
            const lastMsg = await conn.execute(
                `SELECT content, sent_at
                 FROM messages
                 WHERE (sender_id = :a AND receiver_id = :b)
                    OR (sender_id = :b AND receiver_id = :a)
                 ORDER BY sent_at DESC`,
                { a: req.user.user_id, b: row.USER_ID },
                { outFormat: oracledb.OUT_FORMAT_OBJECT }
            );

            const unread = await conn.execute(
                `SELECT COUNT(*) as cnt
                 FROM messages
                 WHERE sender_id = :a AND receiver_id = :b AND is_read = 0`,
                { a: row.USER_ID, b: req.user.user_id },
                { outFormat: oracledb.OUT_FORMAT_OBJECT }
            );

            conversations.push({
                user_id: row.USER_ID,
                full_name: row.FULL_NAME,
                role: row.ROLE,
                last_message: lastMsg.rows[0]?.CONTENT || null,
                last_sent_at: lastMsg.rows[0]?.SENT_AT || null,
                unread_count: unread.rows[0]?.CNT || 0
            });
        }

        conversations.sort((a, b) => {
            if (!a.last_sent_at) return 1;
            if (!b.last_sent_at) return -1;
            return new Date(b.last_sent_at) - new Date(a.last_sent_at);
        });

        res.json(conversations);
    } catch (err) {
        console.error(err);
        res.status(500).json({ error: 'Erreur serveur' });
    } finally {
        if (conn) await conn.close();
    }
});

router.get('/:userId', authMiddleware, async (req, res) => {
    const otherId = parseInt(req.params.userId);
    let conn;
    try {
        conn = await getConnection();

        const result = await conn.execute(
            `SELECT message_id, sender_id, receiver_id, content, is_read, sent_at
             FROM messages
             WHERE (sender_id = :a AND receiver_id = :b)
                OR (sender_id = :b AND receiver_id = :a)
             ORDER BY sent_at ASC`,
            { a: req.user.user_id, b: otherId },
            { outFormat: oracledb.OUT_FORMAT_OBJECT }
        );

        await conn.execute(
            `UPDATE messages SET is_read = 1
             WHERE sender_id = :a AND receiver_id = :b AND is_read = 0`,
            { a: otherId, b: req.user.user_id },
            { autoCommit: true }
        );

        res.json(result.rows.map(r => ({
            message_id:  r.MESSAGE_ID,
            sender_id:   r.SENDER_ID,
            receiver_id: r.RECEIVER_ID,
            content:     r.CONTENT,
            is_read:     r.IS_READ,
            sent_at:     r.SENT_AT,
            is_mine:     r.SENDER_ID === req.user.user_id
        })));
    } catch (err) {
        console.error(err);
        res.status(500).json({ error: 'Erreur serveur' });
    } finally {
        if (conn) await conn.close();
    }
});

router.post('/', authMiddleware, async (req, res) => {
    const { receiver_id, content } = req.body;
    if (!receiver_id || !content) {
        return res.status(400).json({ error: 'receiver_id et content requis' });
    }

    let conn;
    try {
        conn = await getConnection();

        await conn.execute(
            `INSERT INTO messages (sender_id, receiver_id, content, sent_at, is_read)
             VALUES (:a, :b, :c, SYSDATE, 0)`,
            { a: req.user.user_id, b: parseInt(receiver_id), c: content },
            { autoCommit: true }
        );

        res.status(201).json({
            message_id: 0,
            sender_id:   req.user.user_id,
            receiver_id: parseInt(receiver_id),
            content:     content,
            sent_at:     new Date(),
            is_mine:     true
        });
    } catch (err) {
        console.error(err);
        res.status(500).json({ error: 'Erreur serveur' });
    } finally {
        if (conn) await conn.close();
    }
});

module.exports = router;
