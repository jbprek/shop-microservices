/** The shop's roles as Keycloak issues them (docs/adr/0023). @typedef {'user' | 'clerk' | 'manager' | 'superuser'} Role */

/** Same hierarchy as the services: superuser > manager > clerk, and superuser > user. */
const IMPLIED = {
  superuser: ['manager', 'clerk', 'user'],
  manager: ['clerk'],
  clerk: [],
  user: [],
};

/**
 * The roles of an access token, from its `realm_access.roles` claim, with the roles they imply.
 *
 * @param {unknown} payload the token's claims
 * @returns {Set<Role>}
 */
export function rolesOf(payload) {
  const granted = payload?.realm_access?.roles;
  const roles = new Set();
  if (!Array.isArray(granted)) {
    return roles;
  }
  for (const role of granted) {
    if (role in IMPLIED) {
      roles.add(role);
      IMPLIED[role].forEach((implied) => roles.add(implied));
    }
  }
  return roles;
}
