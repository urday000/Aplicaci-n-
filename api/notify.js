const admin = require('firebase-admin');

if (!admin.apps.length) {
  const raw = process.env.FIREBASE_SERVICE_ACCOUNT || '';
  const json = raw.slice(raw.indexOf('{'), raw.lastIndexOf('}') + 1);
  admin.initializeApp({
    credential: admin.credential.cert(JSON.parse(json))
  });
}

module.exports = async (req, res) => {
  if (req.method !== 'POST') return res.status(405).json({ error: 'Método no permitido' });
  try {
    const { idToken, coupleId, kind, thumb } = req.body || {};
    const decoded = await admin.auth().verifyIdToken(idToken);

    const couple = await admin.firestore().doc('couples/' + coupleId).get();
    const members = couple.exists ? (couple.data().members || []) : [];
    if (!members.includes(decoded.uid)) return res.status(403).json({ error: 'No eres parte de este espacio' });

    const otherUid = members.find(u => u !== decoded.uid);
    if (!otherUid) return res.status(200).json({ sent: false });

    const other = await admin.firestore().doc('users/' + otherUid).get();
    const token = other.exists ? other.data().pushToken : null;
    if (!token) return res.status(200).json({ sent: false });

    const body = kind === 'draw' ? 'Tu pareja hizo un dibujo nuevo \u2661' : 'Tienes un aviso de Luma';
    await admin.messaging().send({
      token,
      data: {
        kind: String(kind || ''),
        title: 'Luma',
        body,
        thumb: String(thumb || '')
      },
      android: { priority: 'high' }
    });
    return res.status(200).json({ sent: true });
  } catch (e) {
    return res.status(500).json({ error: String(e && e.message ? e.message : e) });
  }
};
