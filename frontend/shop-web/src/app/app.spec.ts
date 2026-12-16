import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { App } from './app';
import { Session } from './core/session';

describe('App', () => {
  const authenticated = signal(false);
  const session = {
    authenticated,
    username: signal('alice'),
    accountUrl: () => 'http://idp/account',
    login: vi.fn(),
    signUp: vi.fn(),
    logout: vi.fn(),
  };

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      imports: [App],
      providers: [provideRouter([]), { provide: Session, useValue: session }],
    });
  });

  it('offers sign in and sign up to visitors', async () => {
    authenticated.set(false);
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();

    const text = (fixture.nativeElement as HTMLElement).textContent;
    expect(text).toContain('Sign in');
    expect(text).toContain('Sign up');
  });

  it('shows the signed-in customer', async () => {
    authenticated.set(true);
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();

    const text = (fixture.nativeElement as HTMLElement).textContent;
    expect(text).toContain('alice');
    expect(text).not.toContain('Sign up');
  });
});
