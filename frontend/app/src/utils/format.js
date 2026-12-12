const CURRENCY = process.env.REACT_APP_CURRENCY || 'INR';
const LOCALE = process.env.REACT_APP_LOCALE || 'en-IN';

const formatter = new Intl.NumberFormat(LOCALE, { style: 'currency', currency: CURRENCY });

/** formatPrice(2499) -> "₹2,499.00" */
export const formatPrice = (value) => formatter.format(Number(value || 0));
