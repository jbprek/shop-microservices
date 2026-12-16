/** The shop's roles as Keycloak issues them (docs/adr/0023). */
export type Role = 'user' | 'clerk' | 'manager' | 'superuser';

/** Same hierarchy as the services: superuser > manager > clerk, and superuser > user. */
const IMPLIED: Record<Role, Role[]> = {
  superuser: ['manager', 'clerk', 'user'],
  manager: ['clerk'],
  clerk: [],
  user: [],
};

/** The roles of an access token, from its `realm_access.roles` claim, with the roles they imply. */
export function rolesOf(payload: unknown): Set<Role> {
  const granted = (payload as { realm_access?: { roles?: unknown } } | null)?.realm_access?.roles;
  const roles = new Set<Role>();
  if (!Array.isArray(granted)) {
    return roles;
  }
  for (const role of granted) {
    if (role in IMPLIED) {
      roles.add(role as Role);
      IMPLIED[role as Role].forEach((implied) => roles.add(implied));
    }
  }
  return roles;
}
