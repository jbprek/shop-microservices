import { rolesOf } from './roles';

describe('rolesOf', () => {
  it('reads the realm roles and adds the roles they imply', () => {
    expect([...rolesOf({ realm_access: { roles: ['superuser'] } })].sort()).toEqual([
      'clerk',
      'manager',
      'superuser',
      'user',
    ]);
    expect([...rolesOf({ realm_access: { roles: ['manager', 'offline_access'] } })].sort()).toEqual(
      ['clerk', 'manager'],
    );
    expect([...rolesOf({ realm_access: { roles: ['user'] } })]).toEqual(['user']);
  });

  it('has no roles without the claim', () => {
    expect(rolesOf(null).size).toBe(0);
    expect(rolesOf({ realm_access: { roles: 'user' } }).size).toBe(0);
  });
});
