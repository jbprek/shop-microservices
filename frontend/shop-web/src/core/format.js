/** 4.5, 'EUR' → "€4.50" in the browser's locale. */
export function money(amount, currency) {
  try {
    return new Intl.NumberFormat(undefined, { style: 'currency', currency }).format(amount);
  } catch {
    return `${amount.toFixed(2)} ${currency}`;
  }
}

export function dateTime(iso, style = 'medium') {
  return iso
    ? new Intl.DateTimeFormat(undefined, { dateStyle: style, timeStyle: 'short' }).format(
        new Date(iso),
      )
    : '';
}

export function shortId(id) {
  return id.slice(0, 8);
}
