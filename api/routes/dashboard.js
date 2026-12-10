const express  = require('express');
const oracledb = require('oracledb');
const { getConnection } = require('../config/db');
const { authMiddleware, requireRole } = require('../middleware/auth');
const router = express.Router();

router.get('/by-deliverer', authMiddleware, requireRole('CONTROLLER'), async (req, res) => {
    let conn;
    try {
        conn = await getConnection();

        const totals = await conn.execute(
            `SELECT
                COUNT(*) AS total,
                SUM(CASE WHEN status = 'PENDING'   THEN 1 ELSE 0 END) AS pending,
                SUM(CASE WHEN status = 'FAILED'    THEN 1 ELSE 0 END) AS failed,
                SUM(CASE WHEN status = 'DELIVERED' THEN 1 ELSE 0 END) AS delivered
             FROM deliveries
             WHERE TRUNC(scheduled_date) = TRUNC(SYSDATE)`,
            {},
            { outFormat: oracledb.OUT_FORMAT_OBJECT }
        );

        const byDeliverer = await conn.execute(
            `SELECT
                u.user_id        AS deliverer_id,
                u.full_name      AS deliverer_name,
                COUNT(d.delivery_id) AS total_deliveries,
                SUM(CASE WHEN d.status = 'PENDING'   THEN 1 ELSE 0 END) AS pending_count,
                SUM(CASE WHEN d.status = 'FAILED'    THEN 1 ELSE 0 END) AS failed_count,
                SUM(CASE WHEN d.status = 'DELIVERED' THEN 1 ELSE 0 END) AS delivered_count
             FROM users u
             JOIN deliveries d ON d.deliverer_id = u.user_id
             WHERE u.role = 'DELIVERER'
               AND u.is_active = 1
               AND TRUNC(d.scheduled_date) = TRUNC(SYSDATE)
             GROUP BY u.user_id, u.full_name
             ORDER BY failed_count DESC, pending_count DESC`,
            {},
            { outFormat: oracledb.OUT_FORMAT_OBJECT }
        );

        const deliveries = await conn.execute(
            `SELECT
                d.delivery_id,
                d.order_number,
                d.status,
                d.amount,
                d.payment_method,
                d.delivery_address,
                d.delivery_city,
                d.failure_reason,
                d.deliverer_id,
                c.full_name AS client_name,
                c.phone     AS client_phone
             FROM deliveries d
             JOIN clients c ON c.client_id = d.client_id
             WHERE TRUNC(d.scheduled_date) = TRUNC(SYSDATE)
               AND d.status IN ('PENDING', 'FAILED')
             ORDER BY d.deliverer_id, d.stop_order`,
            {},
            { outFormat: oracledb.OUT_FORMAT_OBJECT }
        );

        const t = totals.rows[0];

        const deliveriesMap = {};
        deliveries.rows.forEach(r => {
            const uid = r.DELIVERER_ID;
            if (!deliveriesMap[uid]) deliveriesMap[uid] = [];
            deliveriesMap[uid].push({
                delivery_id:      r.DELIVERY_ID,
                order_number:     r.ORDER_NUMBER,
                status:           r.STATUS,
                amount:           r.AMOUNT,
                payment_method:   r.PAYMENT_METHOD,
                delivery_address: r.DELIVERY_ADDRESS,
                delivery_city:    r.DELIVERY_CITY,
                failure_reason:   r.FAILURE_REASON,
                client_name:      r.CLIENT_NAME,
                client_phone:     r.CLIENT_PHONE
            });
        });

        res.json({
            summary: {
                total:     t.TOTAL,
                pending:   t.PENDING,
                failed:    t.FAILED,
                delivered: t.DELIVERED
            },
            deliverers: byDeliverer.rows.map(r => ({
                deliverer_id:   r.DELIVERER_ID,
                deliverer_name: r.DELIVERER_NAME,
                total:          r.TOTAL_DELIVERIES,
                pending:        r.PENDING_COUNT,
                failed:         r.FAILED_COUNT,
                delivered:      r.DELIVERED_COUNT,
                deliveries:     deliveriesMap[r.DELIVERER_ID] || []
            }))
        });

    } catch (err) {
        console.error(err);
        res.status(500).json({ error: 'Erreur serveur' });
    } finally {
        if (conn) await conn.close();
    }
});

router.get('/deliverers', authMiddleware, requireRole('CONTROLLER'), async (req, res) => {
    let conn;
    try {
        conn = await getConnection();
        const result = await conn.execute(
            `SELECT user_id, full_name, username FROM users
             WHERE role = 'DELIVERER' AND is_active = 1
             ORDER BY full_name`,
            {},
            { outFormat: oracledb.OUT_FORMAT_OBJECT }
        );
        res.json(result.rows.map(r => ({
            user_id:   r.USER_ID,
            full_name: r.FULL_NAME,
            username:  r.USERNAME
        })));
    } catch (err) {
        console.error(err);
        res.status(500).json({ error: 'Erreur serveur' });
    } finally {
        if (conn) await conn.close();
    }
});

router.get('/by-client', authMiddleware, requireRole('CONTROLLER'), async (req, res) => {
    let conn;
    try {
        conn = await getConnection();
        const result = await conn.execute(
            `SELECT
                d.delivery_id,
                d.order_number,
                d.status,
                d.failure_reason,
                c.client_id,
                c.full_name AS client_name,
                c.phone     AS client_phone,
                u.full_name AS deliverer_name
             FROM deliveries d
             JOIN clients c ON c.client_id  = d.client_id
             JOIN users u   ON u.user_id    = d.deliverer_id
             WHERE TRUNC(d.scheduled_date) = TRUNC(SYSDATE)
               AND d.status IN ('PENDING', 'FAILED')
             ORDER BY d.status DESC, c.full_name`,
            {},
            { outFormat: oracledb.OUT_FORMAT_OBJECT }
        );

        res.json(result.rows.map(r => ({
            delivery_id:    r.DELIVERY_ID,
            order_number:   r.ORDER_NUMBER,
            status:         r.STATUS,
            failure_reason: r.FAILURE_REASON,
            client: {
                client_id: r.CLIENT_ID,
                name:      r.CLIENT_NAME,
                phone:     r.CLIENT_PHONE
            },
            deliverer_name: r.DELIVERER_NAME
        })));
    } catch (err) {
        console.error(err);
        res.status(500).json({ error: 'Erreur serveur' });
    } finally {
        if (conn) await conn.close();
    }
});

module.exports = router;
