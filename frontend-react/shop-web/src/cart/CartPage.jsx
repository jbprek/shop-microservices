import AddIcon from '@mui/icons-material/Add';
import DeleteIcon from '@mui/icons-material/Delete';
import RemoveIcon from '@mui/icons-material/Remove';
import RemoveShoppingCartIcon from '@mui/icons-material/RemoveShoppingCart';
import ShoppingBagIcon from '@mui/icons-material/ShoppingBag';
import {
  Alert,
  Box,
  Button,
  Card,
  CardActions,
  CardContent,
  Divider,
  IconButton,
  LinearProgress,
  Link,
  Stack,
  Typography,
} from '@mui/material';
import { Fragment } from 'react';
import { Link as RouterLink, useNavigate } from 'react-router';

import { usePlaceOrder } from '../core/api';
import { money } from '../core/format';
import { useSession } from '../core/session';
import { Empty } from '../shell/Empty';
import { MAX_QUANTITY, useCart } from './cart';

/** The cart and checkout. Placing the order needs a customer login; the cart survives the trip to the login page. */
export function CartPage() {
  const cart = useCart();
  const session = useSession();
  const placeOrder = usePlaceOrder();
  const navigate = useNavigate();

  if (cart.lines.length === 0) {
    return (
      <>
        <Typography variant="h1">Your cart</Typography>
        <Empty icon={<RemoveShoppingCartIcon />}>
          <Typography>Your cart is empty.</Typography>
          <Button variant="contained" component={RouterLink} to="/">
            Browse the shop
          </Button>
        </Empty>
      </>
    );
  }

  const order = () =>
    placeOrder.mutate(
      cart.lines.map((line) => ({ productId: line.productId, quantity: line.quantity })),
      {
        onSuccess: (placed) => {
          cart.clear();
          void navigate(`/orders/${placed.id}?placed=true`);
        },
      },
    );

  return (
    <>
      <Typography variant="h1">Your cart</Typography>
      <Box
        sx={{
          display: 'grid',
          gridTemplateColumns: { xs: '1fr', md: '1fr 320px' },
          gap: 3,
          alignItems: 'start',
        }}
      >
        <Card>
          {cart.lines.map((line, index) => (
            <Fragment key={line.productId}>
              {index > 0 && <Divider />}
              <Box
                sx={{
                  display: 'grid',
                  gridTemplateColumns: '1fr auto 110px auto',
                  alignItems: 'center',
                  gap: 1.5,
                  px: 2,
                  py: 1,
                }}
              >
                <Box>
                  <Link
                    component={RouterLink}
                    to={`/products/${line.productId}`}
                    underline="hover"
                    color="inherit"
                  >
                    <Typography variant="subtitle2">{line.name}</Typography>
                  </Link>
                  <Typography variant="caption" color="text.secondary">
                    {line.sku}
                  </Typography>
                </Box>
                <Stack direction="row" sx={{ alignItems: 'center' }}>
                  <IconButton
                    aria-label={`One less: ${line.name}`}
                    onClick={() => cart.setQuantity(line.productId, line.quantity - 1)}
                  >
                    <RemoveIcon />
                  </IconButton>
                  <Typography sx={{ minWidth: 28, textAlign: 'center' }}>
                    {line.quantity}
                  </Typography>
                  <IconButton
                    aria-label={`One more: ${line.name}`}
                    disabled={line.quantity >= MAX_QUANTITY}
                    onClick={() => cart.setQuantity(line.productId, line.quantity + 1)}
                  >
                    <AddIcon />
                  </IconButton>
                </Stack>
                <Typography sx={{ textAlign: 'right' }}>
                  {money(line.unitPrice * line.quantity, line.currency)}
                </Typography>
                <IconButton
                  aria-label={`Remove: ${line.name}`}
                  onClick={() => cart.remove(line.productId)}
                >
                  <DeleteIcon />
                </IconButton>
              </Box>
            </Fragment>
          ))}
        </Card>

        <Card>
          <CardContent>
            <Stack direction="row" sx={{ justifyContent: 'space-between' }}>
              <Typography variant="h6">Total</Typography>
              <Typography variant="h6">{money(cart.total, cart.currency)}</Typography>
            </Stack>
            <Typography variant="body2" color="text.secondary" sx={{ mt: 1 }}>
              Prices are confirmed when the order is placed. Stock is reserved right after.
            </Typography>
            {cart.mixedCurrencies && (
              <Alert severity="error" sx={{ mt: 2 }}>
                An order can only contain products priced in one currency.
              </Alert>
            )}
          </CardContent>
          {placeOrder.isPending && <LinearProgress />}
          <CardActions sx={{ flexDirection: 'column', gap: 1, p: 2 }}>
            {session.authenticated ? (
              <Button
                fullWidth
                variant="contained"
                startIcon={<ShoppingBagIcon />}
                disabled={placeOrder.isPending || cart.mixedCurrencies || !session.hasRole('user')}
                onClick={order}
              >
                Place order
              </Button>
            ) : (
              <>
                <Button fullWidth variant="contained" onClick={() => session.login('/cart')}>
                  Sign in to order
                </Button>
                <Button
                  fullWidth
                  onClick={() => session.signUp('/cart')}
                  sx={{ ml: '0 !important' }}
                >
                  New here? Create an account
                </Button>
              </>
            )}
          </CardActions>
        </Card>
      </Box>
    </>
  );
}
