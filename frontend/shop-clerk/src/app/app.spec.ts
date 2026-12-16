import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { App } from './app';
import { Session } from './core/session';

describe('App', () => {
  const hasRole = vi.fn();

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [App],
      providers: [
        provideRouter([]),
        {
          provide: Session,
          useValue: {
            authenticated: signal(true),
            username: signal('clara'),
            hasRole,
            accountUrl: () => 'http://idp/account',
            logout: vi.fn(),
          },
        },
      ],
    });
  });

  it('shows the clerk and the navigation', async () => {
    hasRole.mockReturnValue(true);
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();

    const text = (fixture.nativeElement as HTMLElement).textContent;
    expect(text).toContain('clara');
    expect(text).toContain('Products');
    expect(text).toContain('Stock');
  });

  it('hides the navigation from users without the clerk role', async () => {
    hasRole.mockReturnValue(false);
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();

    expect((fixture.nativeElement as HTMLElement).textContent).not.toContain('Categories');
  });
});
