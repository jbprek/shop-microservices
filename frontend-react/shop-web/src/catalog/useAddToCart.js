import { useNavigate } from 'react-router';

import { useCart } from '../cart/cart';
import { useNotify } from '../core/notifications';

/** Adds to the cart and offers to open it: `addToCart(product, quantity = 1)`. */
export function useAddToCart() {
  const cart = useCart();
  const notify = useNotify();
  const navigate = useNavigate();
  return (product, quantity = 1) => {
    cart.add(product, quantity);
    notify({
      message: `${product.name} added to the cart`,
      severity: 'success',
      action: { label: 'View cart', run: () => void navigate('/cart') },
    });
  };
}
