/**
 * The register form's fields, as typed (strings).
 *
 * @typedef {object} ProductForm
 * @property {string} sku
 * @property {string} name
 * @property {string} price
 * @property {string} currency
 * @property {string} categoryId
 * @property {string} imageUrl
 * @property {string} description
 */

/** Same rules as the catalog service. */
export const SKU_PATTERN = /^[A-Za-z0-9-]{3,32}$/;
export const CURRENCY_PATTERN = /^[A-Za-z]{3}$/;

/**
 * @param {string} price
 * @returns {string | undefined} the message, if invalid
 */
export function priceError(price) {
  const value = Number(price);
  return price.trim() === '' || !Number.isFinite(value) || value <= 0
    ? 'Must be more than 0'
    : undefined;
}

/**
 * @param {string} currency
 * @returns {string | undefined} the message, if invalid
 */
export function currencyError(currency) {
  return CURRENCY_PATTERN.test(currency.trim()) ? undefined : 'Three letters, e.g. EUR';
}

/**
 * The messages of the invalid fields; empty if the form is valid.
 *
 * @param {ProductForm} form
 * @returns {Partial<Record<keyof ProductForm, string>>}
 */
export function validateProduct(form) {
  const errors = {};
  if (!SKU_PATTERN.test(form.sku.trim())) {
    errors.sku = "3–32 letters, digits or '-'";
  }
  if (!form.name.trim()) {
    errors.name = 'Required';
  } else if (form.name.trim().length > 200) {
    errors.name = 'At most 200 characters';
  }
  errors.price = priceError(form.price);
  errors.currency = currencyError(form.currency);
  if (!form.categoryId) {
    errors.categoryId = 'Required';
  }
  if (form.imageUrl.trim() && !/^https?:\/\/\S+$/.test(form.imageUrl.trim())) {
    errors.imageUrl = 'An http(s) URL';
  }
  return Object.fromEntries(Object.entries(errors).filter(([, message]) => message));
}

/**
 * What the API gets: SKU and currency upper case, empty optional fields left out.
 *
 * @param {ProductForm} form
 * @returns {import('../core/api').NewProduct}
 */
export function toNewProduct(form) {
  return {
    sku: form.sku.trim().toUpperCase(),
    name: form.name.trim(),
    price: Number(form.price),
    currency: form.currency.trim().toUpperCase(),
    categoryId: form.categoryId,
    imageUrl: form.imageUrl.trim() || null,
    description: form.description.trim() || null,
  };
}

/**
 * Products go into categories without subcategories.
 *
 * @param {import('../core/models').Category[]} categories
 */
export function leafCategories(categories) {
  return categories
    .filter((category) => !categories.some((other) => other.parentId === category.id))
    .sort((a, b) => a.pathName.localeCompare(b.pathName));
}
