import AddShoppingCartIcon from '@mui/icons-material/AddShoppingCart';
import SearchOffIcon from '@mui/icons-material/SearchOff';
import { Box, Breadcrumbs, Button, Link, Stack, TextField, Typography } from '@mui/material';
import { useState } from 'react';
import { Link as RouterLink, useParams } from 'react-router';

import { MAX_QUANTITY } from '../cart/cart';
import { useProduct } from '../core/api';
import { money } from '../core/format';
import { Spinner } from '../core/RequireRole';
import { Empty } from '../shell/Empty';
import { ProductImage } from './ProductImage';
import { useAddToCart } from './useAddToCart';

export function ProductPage() {
  const { id = '' } = useParams();
  const product = useProduct(id);
  const addToCart = useAddToCart();
  const [quantity, setQuantity] = useState('1');
  const amount = Number(quantity);
  const valid = Number.isInteger(amount) && amount >= 1 && amount <= MAX_QUANTITY;

  if (product.isPending) {
    return <Spinner />;
  }
  if (product.isError) {
    return (
      <Empty icon={<SearchOffIcon />}>
        <Typography>This product does not exist.</Typography>
        <Button component={RouterLink} to="/">
          Back to the shop
        </Button>
      </Empty>
    );
  }
  const p = product.data;
  return (
    <>
      <Breadcrumbs sx={{ mb: 2 }}>
        <Link component={RouterLink} to="/" underline="hover">
          All products
        </Link>
        {p.categoryPath.map((category) => (
          <Link
            key={category.id}
            component={RouterLink}
            to={`/?category=${category.id}`}
            underline="hover"
          >
            {category.name}
          </Link>
        ))}
      </Breadcrumbs>
      <Box sx={{ display: 'grid', gridTemplateColumns: { xs: '1fr', md: '1fr 1fr' }, gap: 4 }}>
        <Box sx={{ borderRadius: 4, overflow: 'hidden' }}>
          <ProductImage url={p.imageUrl} alt={p.name} iconSize={96} />
        </Box>
        <Box>
          <Typography variant="h1">{p.name}</Typography>
          <Typography color="text.secondary">SKU {p.sku}</Typography>
          <Typography variant="h4" sx={{ my: 2 }}>
            {money(p.price, p.currency)}
          </Typography>
          {p.description && <Typography sx={{ mb: 2 }}>{p.description}</Typography>}
          {p.status === 'ACTIVE' ? (
            <Stack direction="row" spacing={2} sx={{ alignItems: 'center' }}>
              <TextField
                label="Quantity"
                type="number"
                value={quantity}
                onChange={(event) => setQuantity(event.target.value)}
                error={!valid}
                slotProps={{ htmlInput: { min: 1, max: MAX_QUANTITY } }}
                sx={{ width: 120 }}
              />
              <Button
                variant="contained"
                startIcon={<AddShoppingCartIcon />}
                disabled={!valid}
                onClick={() => addToCart(p, amount)}
              >
                Add to cart
              </Button>
            </Stack>
          ) : (
            <Typography color="error">This product is no longer available.</Typography>
          )}
        </Box>
      </Box>
    </>
  );
}
