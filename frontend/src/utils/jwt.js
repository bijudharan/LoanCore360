export const decodeJwt = (token) => {
  if (!token) return null;
  try {
    const payload = token.split('.')[1];
    const padded = payload.padEnd(payload.length + ((4 - (payload.length % 4)) % 4), '=');
    const base64 = padded.replace(/-/g, '+').replace(/_/g, '/');
    const json = decodeURIComponent(
      atob(base64)
        .split('')
        .map((c) => '%' + ('00' + c.charCodeAt(0).toString(16)).slice(-2))
        .join('')
    );
    return JSON.parse(json);
  } catch {
    return null;
  }
};

export const extractUserFromToken = (token) => {
  const claims = decodeJwt(token);
  if (!claims) return null;
  return {
    userId: claims.userId != null ? Number(claims.userId) : null,
    username: claims.sub,
    role: claims.role,
    exp: claims.exp,
  };
};
