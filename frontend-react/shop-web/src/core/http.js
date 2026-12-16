import { ApiError } from './errors';

/**
 * @typedef {Record<string, string | number | null | undefined>} Query query parameters; empty values are left out
 *
 * @typedef {object} RequestOptions
 * @property {'GET' | 'POST' | 'PUT' | 'DELETE'} [method] default GET
 * @property {Query} [query]
 * @property {unknown} [body] sent as JSON
 *
 * @typedef {(path: string, options?: RequestOptions) => Promise<any>} Http calls `<apiUrl><path>`; rejects with an
 *   ApiError
 */

/**
 * Calls the API: JSON in and out, the bearer token when signed in. It only ever calls `apiUrl`, so the token never
 * goes to another host.
 *
 * @param {string} apiUrl
 * @param {() => Promise<string | undefined>} token the current access token, if signed in
 * @returns {Http}
 */
export function createHttp(apiUrl, token) {
  return async (path, { method = 'GET', query, body } = {}) => {
    const url = new URL(apiUrl + path);
    for (const [name, value] of Object.entries(query ?? {})) {
      if (value !== null && value !== undefined && value !== '') {
        url.searchParams.set(name, String(value));
      }
    }
    const headers = { Accept: 'application/json' };
    const bearer = await token();
    if (bearer) {
      headers['Authorization'] = `Bearer ${bearer}`;
    }
    if (body !== undefined) {
      headers['Content-Type'] = 'application/json';
    }

    let response;
    try {
      response = await fetch(url, {
        method,
        headers,
        body: body === undefined ? undefined : JSON.stringify(body),
      });
    } catch {
      throw new ApiError(0);
    }
    if (!response.ok) {
      throw new ApiError(response.status, await problemOf(response));
    }
    return response.status === 204 ? undefined : await response.json();
  };
}

async function problemOf(response) {
  try {
    return await response.json();
  } catch {
    return {};
  }
}
