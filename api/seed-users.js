require('dotenv').config();
const bcrypt = require('bcryptjs');
const { initPool, getConnection, closePool } = require('./config/db');

const users = [
    { username: 'controleur1', password: 'controleur123', full_name: 'Ahmed Ben Ali',    email: 'ahmed@linkdelivery.tn',   phone: '+216 20 123 456', role: 'CONTROLLER' },
    { username: 'livreur1',    password: 'livreur123',    full_name: 'Mohamed Trabelsi', email: 'med@linkdelivery.tn',     phone: '+216 22 111 222', role: 'DELIVERER' },
    { username: 'livreur2',    password: 'livreur123',    full_name: 'Youssef Gharbi',   email: 'youssef@linkdelivery.tn', phone: '+216 25 333 444', role: 'DELIVERER' },
    { username: 'livreur3',    password: 'livreur123',    full_name: 'Khalil Mansouri',  email: 'khalil@linkdelivery.tn',  phone: '+216 27 555 666', role: 'DELIVERER' }
];

async function seedUsers() {
    await initPool();
    let conn;
    try {
        conn = await getConnection();
        for (const u of users) {
            await conn.execute(
                `INSERT INTO users (username, password_hash, full_name, email, phone, role, is_active)
                 VALUES (:username, :hash, :full_name, :email, :phone, :role, 1)`,
                {
                    username:  u.username,
                    hash:      await bcrypt.hash(u.password, 10),
                    full_name: u.full_name,
                    email:     u.email,
                    phone:     u.phone,
                    role:      u.role
                },
                { autoCommit: true }
            );
            console.log(`${u.role.padEnd(10)} ${u.username}`);
        }
    } catch (err) {
        console.error(err.errorNum === 1 ? 'Utilisateur déjà existant' : err.message);
    } finally {
        if (conn) await conn.close();
        await closePool();
    }
}

seedUsers();
