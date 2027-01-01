'use strict';

const { handleProxyRequest } = require('../../lib/proxyCore');

exports.handler = async (event) => {
  if (event.httpMethod !== 'POST') {
    return {
      statusCode: 405,
      headers: { 'Content-Type': 'application/json; charset=utf-8' },
      body: JSON.stringify({ error: 'Méthode non autorisée.' })
    };
  }

  try {
    const body = event.body ? JSON.parse(event.body) : {};
    const userKey = event.headers?.['x-user-api-key'] || event.headers?.['X-User-Api-Key'] || '';
    const data = await handleProxyRequest(body, userKey);
    return {
      statusCode: 200,
      headers: {
        'Content-Type': 'application/json; charset=utf-8',
        'Cache-Control': 'no-store'
      },
      body: JSON.stringify(data)
    };
  } catch (err) {
    return {
      statusCode: 502,
      headers: { 'Content-Type': 'application/json; charset=utf-8' },
      body: JSON.stringify({ error: err.message || 'Erreur proxy API.' })
    };
  }
};
