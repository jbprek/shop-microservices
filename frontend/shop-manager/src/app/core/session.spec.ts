import { decode } from './session';

describe('decode', () => {
  it('reads the claims of a JWT, including non-ASCII names', () => {
    const claims = { preferred_username: 'zoë', realm_access: { roles: ['user'] } };
    const body = btoa(String.fromCharCode(...new TextEncoder().encode(JSON.stringify(claims))))
      .replace(/\+/g, '-')
      .replace(/\//g, '_')
      .replace(/=+$/, '');

    expect(decode(`header.${body}.signature`)).toEqual(claims);
  });

  it('returns null for something that is not a JWT', () => {
    expect(decode(undefined)).toBeNull();
    expect(decode('garbage')).toBeNull();
    expect(decode('a.%%%.c')).toBeNull();
  });
});
