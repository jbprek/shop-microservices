import { ApiError, messageOf } from './errors';
import { createHttp } from './http';
import { shouldRetry } from './providers';

describe('http', () => {
  const fetchMock = vi.fn();

  beforeEach(() => {
    fetchMock.mockReset();
    vi.stubGlobal('fetch', fetchMock);
  });

  afterEach(() => vi.unstubAllGlobals());

  const json = (body, status = 200) =>
    new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } });

  it('sends JSON with the bearer token and leaves empty query values out', async () => {
    fetchMock.mockResolvedValue(json({ id: 'o1' }, 201));
    const http = createHttp('http://api', async () => 'token-1');

    const order = await http('/api/orders', {
      method: 'POST',
      body: { items: [] },
      query: { a: 1, b: null, c: '' },
    });

    expect(order).toEqual({ id: 'o1' });
    const [url, init] = fetchMock.mock.calls[0];
    expect(url.toString()).toBe('http://api/api/orders?a=1');
    expect(init.method).toBe('POST');
    expect(init.body).toBe('{"items":[]}');
    expect(init.headers).toMatchObject({
      Authorization: 'Bearer token-1',
      'Content-Type': 'application/json',
    });
  });

  it('sends no Authorization header when nobody is signed in', async () => {
    fetchMock.mockResolvedValue(json([]));
    await createHttp('http://api', async () => undefined)('/api/categories');

    expect(fetchMock.mock.calls[0][1].headers).not.toHaveProperty('Authorization');
  });

  it('turns problem details and network failures into ApiErrors', async () => {
    const http = createHttp('http://api', async () => undefined);

    fetchMock.mockResolvedValue(
      json({ title: 'Business rule violated', detail: 'Order cannot be cancelled' }, 422),
    );
    const rejected = await http('/x').catch((error) => error);
    expect(rejected).toBeInstanceOf(ApiError);
    expect(messageOf(rejected)).toBe('Order cannot be cancelled');

    fetchMock.mockRejectedValue(new TypeError('Failed to fetch'));
    const offline = await http('/x').catch((error) => error);
    expect(offline.status).toBe(0);
    expect(messageOf(offline)).toContain('not reachable');
  });

  it('explains common failures', () => {
    expect(messageOf(new ApiError(403))).toContain('not allowed');
    expect(messageOf(new ApiError(401))).toContain('sign in');
    expect(messageOf(new ApiError(500, { title: 'Boom' }))).toBe('Boom');
    expect(messageOf(new Error('x'))).toBe('Something went wrong');
  });

  it('retries only failures that may go away by themselves', () => {
    expect(shouldRetry(0, new ApiError(0))).toBe(true);
    expect(shouldRetry(0, new ApiError(503))).toBe(true);
    expect(shouldRetry(2, new ApiError(503))).toBe(false);
    expect(shouldRetry(0, new ApiError(404))).toBe(false);
  });
});
