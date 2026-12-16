import { authConfig } from './auth-config';

describe('authConfig', () => {
  const config = authConfig(
    {
      apiUrl: 'http://api.example',
      issuer: 'http://idp.example/realms/shop',
      clientId: 'shop-manager',
    },
    'http://shop.example',
  );

  it('uses the code flow with refresh tokens and returns to this app', () => {
    expect(config.responseType).toBe('code');
    expect(config.useRefreshToken).toBe(true);
    expect(config.authority).toBe('http://idp.example/realms/shop');
    expect(config.redirectUrl).toBe('http://shop.example');
    expect(config.postLogoutRedirectUri).toBe('http://shop.example');
  });

  it('sends the token to the API only', () => {
    expect(config.secureRoutes).toEqual(['http://api.example/']);
  });
});
