/** A failed API call, with its RFC 9457 problem detail if the API sent one. Status 0: no answer at all. */
export class ApiError extends Error {
  /**
   * @param {number} status HTTP status, 0 if there was no answer
   * @param {import('./models').ProblemDetail} [problem]
   */
  constructor(status, problem = {}) {
    super(problem.detail || problem.title || `HTTP ${status}`);
    this.name = 'ApiError';
    this.status = status;
    this.problem = problem;
  }
}

/**
 * A readable message for a failed API call.
 *
 * @param {unknown} error
 * @returns {string}
 */
export function messageOf(error) {
  if (!(error instanceof ApiError)) {
    return 'Something went wrong';
  }
  if (error.status === 0) {
    return 'The shop is not reachable. Please try again shortly.';
  }
  if (error.status === 401) {
    return 'Please sign in again.';
  }
  if (error.status === 403) {
    return 'You are not allowed to do this.';
  }
  return error.problem.detail || error.problem.title || `Request failed (HTTP ${error.status})`;
}
