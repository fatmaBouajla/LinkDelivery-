const express = require('express');
const oracledb = require('oracledb');
const { getConnection } = require('../config/db');
const { authMiddleware, requireRole } = require('../middleware/auth');
const router = express.Router();

router.get('/today', authMiddleware, requireRole('CONTROLLER'), async (req, res) => {
    let conn;
    try {
        conn = await getConnection();
        const result = await conn.execute(
            `SELECT * FROM v_active_deliveries_today`,
            {},
            { outFormat: oracledb.OUT_FORMAT_OBJECT }
        );
        res.json(result.rows.map(formatDelivery));
    } catch (err) {
        console.error(err);
        res.status(500).json({ error: 'Erreur serveur' });
    } finally {
        if (conn) await conn.close();
    }
});

router.get('/search', authMiddleware, requireRole('CONTROLLER'), async (req, res) => {
    const { date_start, date_end, deliverer_id, status, search } = req.query;
    let conn;
    try {
        conn = await getConnection();

        let sql = `
            SELECT
                d.delivery_id, d.order_number, d.status, d.amount,
                d.payment_method, d.scheduled_date, d.failure_reason,
                c.full_name AS client_name, c.phone AS client_phone,
                u.full_name AS deliverer_name, u.user_id AS deliverer_id,
                d.delivery_address, d.delivery_city, d.failed_at, d.delivered_at
            FROM deliveries d
            JOIN clients c ON c.client_id = d.client_id
            JOIN users u   ON u.user_id   = d.deliverer_id
            WHERE 1=1
        `;
        const binds = {};

        if (date_start) {
            sql += ` AND d.scheduled_date >= TO_DATE(:a, 'YYYY-MM-DD')`;
            binds.a = date_start;
        }
        if (date_end) {
            sql += ` AND d.scheduled_date <= TO_DATE(:b, 'YYYY-MM-DD')`;
            binds.b = date_end;
        }
        if (deliverer_id) {
            sql += ` AND d.deliverer_id = :c`;
            binds.c = parseInt(deliverer_id);
        }
        if (status && status !== 'ALL') {
            sql += ` AND d.status = :d`;
            binds.d = status;
        }
        if (search) {
            sql += ` AND (UPPER(d.order_number) LIKE UPPER(:e) OR UPPER(c.full_name) LIKE UPPER(:e))`;
            binds.e = `%${search}%`;
        }

        sql += ` ORDER BY d.scheduled_date DESC, d.stop_order`;

        const result = await conn.execute(sql, binds, { outFormat: oracledb.OUT_FORMAT_OBJECT });
        res.json(result.rows.map(formatDelivery));
    } catch (err) {
        console.error(err);
        res.status(500).json({ error: 'Erreur serveur' });
    } finally {
        if (conn) await conn.close();
    }
});

router.get('/driver/tour', authMiddleware, requireRole('DELIVERER'), async (req, res) => {
    let conn;
    try {
        conn = await getConnection();
        const result = await conn.execute(
            `SELECT * FROM v_driver_tour WHERE deliverer_id = :a`,
            { a: req.user.user_id },
            { outFormat: oracledb.OUT_FORMAT_OBJECT }
        );

        const total = result.rows.length;
        const done = result.rows.filter(r => r.STATUS === 'DELIVERED').length;
        const remaining = result.rows.filter(r => r.STATUS !== 'DELIVERED').length;

        res.json({
            summary: { total, done, remaining },
            stops: result.rows.map(r => ({
                delivery_id: r.DELIVERY_ID,
                order_number: r.ORDER_NUMBER,
                status: r.STATUS,
                stop_order: r.STOP_ORDER,
                client_name: r.CLIENT_NAME,
                client_phone: r.CLIENT_PHONE,
                delivery_city: r.DELIVERY_CITY,
                delivery_address: r.DELIVERY_ADDRESS,
                amount: r.AMOUNT,
                payment_method: r.PAYMENT_METHOD,
                nb_articles: r.NB_ARTICLES,
                latitude: r.LATITUDE,
                longitude: r.LONGITUDE
            }))
        });
    } catch (err) {
        console.error(err);
        res.status(500).json({ error: 'Erreur serveur' });
    } finally {
        if (conn) await conn.close();
    }
});

router.patch('/:id/status', authMiddleware, requireRole('DELIVERER'), async (req, res) => {
    const { status, failure_reason } = req.body;
    const deliveryId = parseInt(req.params.id);

    if (!['PENDING', 'DELIVERED', 'FAILED'].includes(status)) {
        return res.status(400).json({ error: 'Statut invalide' });
    }
    if (status === 'FAILED' && !failure_reason) {
        return res.status(400).json({ error: 'La remarque est obligatoire pour Non livre' });
    }

    let conn;
    try {
        conn = await getConnection();

        const check = await conn.execute(
            `SELECT delivery_id, status FROM deliveries WHERE delivery_id = :a AND deliverer_id = :b`,
            { a: deliveryId, b: req.user.user_id },
            { outFormat: oracledb.OUT_FORMAT_OBJECT }
        );

        if (check.rows.length === 0) {
            return res.status(403).json({ error: 'Livraison non autorisee' });
        }

        const currentStatus = check.rows[0].STATUS;

        if (currentStatus === 'DELIVERED') {
            return res.status(400).json({ error: 'Livraison déjà livrée' });
        }
        if (currentStatus === 'FAILED') {
            return res.status(400).json({ error: 'Livraison déjà marquée en échec' });
        }

        if (status === 'FAILED') {
            await conn.execute(
                `UPDATE deliveries
                 SET status = 'FAILED',
                     failure_reason = :a,
                     failed_at = SYSDATE,
                     updated_at = SYSDATE
                 WHERE delivery_id = :b`,
                { a: failure_reason, b: deliveryId },
                { autoCommit: true }
            );

            res.json({
                message: 'Livraison marquée en échec',
                delivery_id: deliveryId,
                status: 'FAILED',
                sync_type: 'IMMEDIATE'
            });
        }

        else if (status === 'DELIVERED') {
            // Persisté par /sync-delivered (batch de fin de journée)
            res.json({
                message: 'Livraison marquée livrée (sync différée à 23h59)',
                delivery_id: deliveryId,
                status: 'DELIVERED',
                sync_type: 'BATCH_23H59'
            });
        }

        else {
            res.status(400).json({ error: 'Action non supportée' });
        }

    } catch (err) {
        console.error(err);
        res.status(500).json({ error: 'Erreur serveur' });
    } finally {
        if (conn) await conn.close();
    }
});

router.post('/sync-delivered', authMiddleware, requireRole('DELIVERER'), async (req, res) => {
    const { deliveries } = req.body;

    if (!deliveries || !Array.isArray(deliveries) || deliveries.length === 0) {
        return res.status(400).json({ error: 'Liste de livraisons requise' });
    }

    let conn;
    try {
        conn = await getConnection();

        let successCount = 0;
        let errorCount = 0;
        const errors = [];

        for (const delivery of deliveries) {
            try {
                const check = await conn.execute(
                    `SELECT delivery_id FROM deliveries
                     WHERE delivery_id = :a AND deliverer_id = :b`,
                    { a: delivery.delivery_id, b: req.user.user_id },
                    { outFormat: oracledb.OUT_FORMAT_OBJECT }
                );

                if (check.rows.length === 0) {
                    errors.push({ delivery_id: delivery.delivery_id, reason: 'Non autorisee' });
                    errorCount++;
                    continue;
                }

                const dAt = delivery.delivered_at
                    ? new Date(delivery.delivered_at)
                    : new Date();

                await conn.execute(
                    `UPDATE deliveries
                     SET status = 'DELIVERED',
                         delivered_at = :a,
                         updated_at = SYSDATE
                     WHERE delivery_id = :b AND status = 'PENDING'`,
                    { a: dAt, b: delivery.delivery_id },
                    { autoCommit: true }
                );

                successCount++;

            } catch (innerErr) {
                errors.push({ delivery_id: delivery.delivery_id, reason: innerErr.message });
                errorCount++;
            }
        }

        res.json({
            message: 'Synchronisation terminee',
            success_count: successCount,
            error_count: errorCount,
            errors: errors
        });

    } catch (err) {
        console.error(err);
        res.status(500).json({ error: 'Erreur serveur' });
    } finally {
        if (conn) await conn.close();
    }
});

router.get('/:id', authMiddleware, async (req, res) => {
    let conn;
    try {
        conn = await getConnection();

        const result = await conn.execute(
            `SELECT
                d.delivery_id, d.order_number, d.status, d.amount,
                d.payment_method, d.nb_articles, d.scheduled_date,
                d.delivery_address, d.delivery_city, d.latitude, d.longitude,
                d.failure_reason, d.failed_at, d.delivered_at, d.stop_order,
                c.full_name AS client_name, c.phone AS client_phone,
                u.full_name AS deliverer_name, u.user_id AS deliverer_id,
                u.phone AS deliverer_phone
             FROM deliveries d
             JOIN clients c ON c.client_id = d.client_id
             JOIN users u   ON u.user_id   = d.deliverer_id
             WHERE d.delivery_id = :a`,
            { a: parseInt(req.params.id) },
            { outFormat: oracledb.OUT_FORMAT_OBJECT }
        );

        if (result.rows.length === 0) {
            return res.status(404).json({ error: 'Livraison non trouvee' });
        }
        if (req.user.role === 'DELIVERER' && result.rows[0].DELIVERER_ID !== req.user.user_id) {
            return res.status(403).json({ error: 'Livraison non autorisee' });
        }

        const items = await conn.execute(
            `SELECT item_id, label, reference, quantity, unit_price
             FROM order_items
             WHERE delivery_id = :a
             ORDER BY item_id`,
            { a: parseInt(req.params.id) },
            { outFormat: oracledb.OUT_FORMAT_OBJECT }
        );

        const r = result.rows[0];
        res.json({
            delivery_id: r.DELIVERY_ID,
            order_number: r.ORDER_NUMBER,
            status: r.STATUS,
            failure_reason: r.FAILURE_REASON,
            amount: r.AMOUNT,
            payment_method: r.PAYMENT_METHOD,
            nb_articles: r.NB_ARTICLES,
            scheduled_date: r.SCHEDULED_DATE,
            delivery_address: r.DELIVERY_ADDRESS,
            delivery_city: r.DELIVERY_CITY,
            latitude: r.LATITUDE,
            longitude: r.LONGITUDE,
            failed_at: r.FAILED_AT,
            delivered_at: r.DELIVERED_AT,
            stop_order: r.STOP_ORDER,
            client: {
                name: r.CLIENT_NAME,
                phone: r.CLIENT_PHONE
            },
            deliverer: {
                user_id: r.DELIVERER_ID,
                name: r.DELIVERER_NAME,
                phone: r.DELIVERER_PHONE
            },
            items: items.rows.map(i => ({
                item_id: i.ITEM_ID,
                label: i.LABEL,
                reference: i.REFERENCE,
                quantity: i.QUANTITY,
                unit_price: i.UNIT_PRICE
            }))
        });
    } catch (err) {
        console.error(err);
        res.status(500).json({ error: 'Erreur serveur' });
    } finally {
        if (conn) await conn.close();
    }
});

function formatDelivery(r) {
    return {
        delivery_id: r.DELIVERY_ID,
        order_number: r.ORDER_NUMBER,
        status: r.STATUS,
        failure_reason: r.FAILURE_REASON,
        amount: r.AMOUNT,
        payment_method: r.PAYMENT_METHOD,
        scheduled_date: r.SCHEDULED_DATE,
        stop_order: r.STOP_ORDER,
        delivery_address: r.DELIVERY_ADDRESS,
        delivery_city: r.DELIVERY_CITY,
        latitude: r.LATITUDE,
        longitude: r.LONGITUDE,
        client_name: r.CLIENT_NAME,
        client_phone: r.CLIENT_PHONE,
        deliverer_name: r.DELIVERER_NAME,
        deliverer_id: r.DELIVERER_ID,
        failed_at: r.FAILED_AT,
        delivered_at: r.DELIVERED_AT
    };
}

module.exports = router;
