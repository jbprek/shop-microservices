/**
 * Settings read at start-up from /config.json, so one build serves every environment (docs/adr/0025).
 *
 * @typedef {object} AppConfig
 * @property {string} apiUrl the API gateway, e.g. http://localhost:8080 (no trailing slash)
 * @property {string} issuer the OpenID Connect issuer (Keycloak realm), e.g. http://localhost:8180/realms/shop
 * @property {string} clientId this app's public client
 */

/** @returns {Promise<AppConfig>} */
export async function loadConfig() {
  const response = await fetch('/config.json', { cache: 'no-store' });
  if (!response.ok) {
    throw new Error(`config.json: HTTP ${response.status}`);
  }
  const config = await response.json();
  return { ...config, apiUrl: config.apiUrl.replace(/\/+$/, '') };
}
