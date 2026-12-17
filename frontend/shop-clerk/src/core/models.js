/**
 * JSON shapes of the shop's REST APIs (see the services' OpenAPI documents). Documentation only: import them in JSDoc,
 * e.g. `@param {import('../core/models').Order} order`.
 *
 * @typedef {object} CategoryRef
 * @property {string} id
 * @property {string} name
 *
 * @typedef {object} Category
 * @property {string} id
 * @property {string} name
 * @property {string | null} parentId null for a top-level category
 * @property {CategoryRef[]} path from the top down to this category
 * @property {string} pathName e.g. "Hardware > Peripherals > Mouse"
 *
 * @typedef {'ACTIVE' | 'DISCONTINUED'} ProductStatus
 *
 * @typedef {object} Product
 * @property {string} id
 * @property {string} sku
 * @property {string} name
 * @property {number} price
 * @property {string} currency ISO 4217, e.g. EUR
 * @property {ProductStatus} status
 * @property {string} categoryId
 * @property {CategoryRef[]} categoryPath
 * @property {string} categoryPathName
 * @property {string | null} imageUrl
 * @property {string | null} description
 *
 * @template T
 * @typedef {object} Page
 * @property {T[]} content
 * @property {number} page zero-based
 * @property {number} size
 * @property {number} totalElements
 * @property {number} totalPages
 * @property {boolean} hasNext
 *
 * @typedef {'PLACED' | 'CONFIRMED' | 'REJECTED' | 'CANCELLED' | 'COMPLETED'} OrderStatus
 *
 * @typedef {object} OrderLine
 * @property {string} productId
 * @property {string} productName
 * @property {number} quantity
 * @property {number} unitPrice
 * @property {number} lineTotal
 *
 * @typedef {object} Order
 * @property {string} id
 * @property {string} customerId the customer's Keycloak user id
 * @property {string | null} customerName null for orders placed before names were recorded
 * @property {OrderStatus} status
 * @property {OrderLine[]} lines
 * @property {number} total
 * @property {string} currency
 * @property {string} placedAt ISO-8601 instant
 * @property {string | null} closedAt
 * @property {string | null} closingReason why it was rejected or cancelled
 *
 * @typedef {object} ProblemDetail RFC 9457, the error body of every API
 * @property {string} [type]
 * @property {string} [title]
 * @property {number} [status]
 * @property {string} [detail]
 * @property {string} [instance]
 *
 * @typedef {object} Stock stock of one product (inventory service)
 * @property {string} productId
 * @property {string} sku
 * @property {number} onHand
 * @property {number} reserved
 * @property {number} available onHand - reserved
 */

export {};
