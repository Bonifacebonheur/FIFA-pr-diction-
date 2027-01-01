'use strict';

const { handleProxyRequest } = require('../lib/proxyCore');

module.exports = async (req, res) => {
  if (req.method !== 'POST') {
    res.status(405).json({ error: 'Méthode non autorisée.' });
    return;
  }

  try {
    const body = typeof req.body === 'string' ? JSON.parse(req.body || '{}') : (req.body || {});
    const userKey = req.headers?.['x-user-api-key'] || '';
    const data = await handleProxyRequest(body, userKey);
    res.setHeader('Cache-Control', 'no-store');
    res.status(200).json(data);
  } catch (err) {
    res.status(502).json({ error: err.message || 'Erreur proxy API.' });
  }
};
