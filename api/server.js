require('dotenv').config();
const express = require('express');
const cors = require('cors');
const { initPool } = require('./config/db');

const app = express();
const PORT = process.env.PORT || 3000;

app.use(cors());
app.use(express.json());

app.use('/api/auth', require('./routes/auth'));
app.use('/api/dashboard', require('./routes/dashboard'));
app.use('/api/deliveries', require('./routes/deliveries'));
app.use('/api/messages', require('./routes/messages'));
app.use('/api/alerts', require('./routes/alerts'));

app.get('/', (req, res) => {
    res.json({ message: 'LinkDelivery API is running', version: '1.0.0' });
});

app.use((err, req, res, next) => {
    console.error(err.stack);
    res.status(500).json({ error: 'Erreur interne du serveur' });
});

initPool().then(() => {
    app.listen(PORT, () => {
        console.log(`LinkDelivery API démarrée sur http://localhost:${PORT}`);
    });
});
