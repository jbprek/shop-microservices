/** A session to hand to a mocked useSession(). */
export function fakeSession(overrides = {}) {
  const { roles = [], ...rest } = overrides;
  return {
    loading: false,
    authenticated: roles.length > 0,
    username: 'alice',
    hasRole: (role) => roles.includes(role),
    login: vi.fn(),
    signUp: vi.fn(),
    logout: vi.fn(),
    accountUrl: 'http://idp/realms/shop/account',
    ...rest,
  };
}
