const oracledb = require('oracledb');
require('dotenv').config();

oracledb.initOracleClient(
    process.env.ORACLE_CLIENT_DIR ? { libDir: process.env.ORACLE_CLIENT_DIR } : undefined
);

let pool;

async function initPool() {
    try {
        pool = await oracledb.createPool({
            user:             process.env.DB_USER,
            password:         process.env.DB_PASSWORD,
            connectionString: process.env.DB_CONNECTION_STRING,
            poolMin:          1,
            poolMax:          5,
            poolIncrement:    1
        });
        console.log('Pool Oracle créé');
    } catch (err) {
        console.error('Erreur création pool Oracle :', err.message);
        process.exit(1);
    }
}

async function getConnection() {
    return await pool.getConnection();
}

async function closePool() {
    if (pool) await pool.close(0);
}

module.exports = { initPool, getConnection, closePool };
