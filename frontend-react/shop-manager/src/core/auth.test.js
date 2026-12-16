import { createUserManager, decode, rolesOfUser } from './auth';

export function jwt(claims) {
  const body = btoa(String.fromCharCode(...new TextEncoder().encode(JSON.stringify(claims))))
    .replace(/\+/g, '-')
    .replace(/\//g, '_')
    .replace(/=+$/, '');
  return `header.${body}.signature`;
}

describe('auth', () => {
  it('uses the code flow against the configured issuer and returns to this app', () => {
    const { settings } = createUserManager(
      { apiUrl: 'http://api', issuer: 'http://idp/realms/shop', clientId: 'shop-manager-react' },
      'http://shop.example',
    );

    expect(settings.authority).toBe('http://idp/realms/shop');
    expect(settings.client_id).toBe('shop-manager-react');
    expect(settings.response_type).toBe('code');
    expect(settings.redirect_uri).toBe('http://shop.example/');
    expect(settings.post_logout_redirect_uri).toBe('http://shop.example/');
    expect(settings.disablePKCE).toBe(false);
  });

  it('decodes JWT claims, including non-ASCII names', () => {
    const claims = { preferred_username: 'zoë', realm_access: { roles: ['user'] } };
    expect(decode(jwt(claims))).toEqual(claims);
    expect(decode(undefined)).toBeNull();
    expect(decode('a.%%%.c')).toBeNull();
  });

  it('takes the roles from the access token', () => {
    const user = { access_token: jwt({ realm_access: { roles: ['manager'] } }) };
    expect([...rolesOfUser(user)].sort()).toEqual(['clerk', 'manager']);
    expect(rolesOfUser(null).size).toBe(0);
  });
});
