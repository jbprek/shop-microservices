package com.example.shop.gateway;

/**
 * Takes one token from a client's bucket.
 */
interface ClientRateLimiter {

	/**
	 * @throws RuntimeException if the bucket store cannot be reached; the caller decides what that means
	 */
	Decision tryConsume(String clientKey);

	/**
	 * @param remaining tokens left after this request, for {@code X-RateLimit-Remaining}
	 */
	record Decision(boolean allowed, long remaining) {}
}
