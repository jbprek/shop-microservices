import AddShoppingCartIcon from '@mui/icons-material/AddShoppingCart';
import { Button, Card, CardActionArea, CardActions, CardContent, Typography } from '@mui/material';
import { Link as RouterLink } from 'react-router';

import { money } from '../core/format';
import { ProductImage } from './ProductImage';

/**
 * @param {object} props
 * @param {import('../core/models').Product} props.product
 * @param {(product: import('../core/models').Product) => void} props.onAdd
 */
export function ProductCard({ product, onAdd }) {
  return (
    <Card sx={{ height: '100%', display: 'flex', flexDirection: 'column' }}>
      <CardActionArea component={RouterLink} to={`/products/${product.id}`} sx={{ flex: 1 }}>
        <ProductImage url={product.imageUrl} alt={product.name} />
        <CardContent>
          <Typography variant="subtitle1" sx={{ fontWeight: 500 }}>
            {product.name}
          </Typography>
          <Typography variant="body2" color="text.secondary">
            {product.categoryPathName}
          </Typography>
        </CardContent>
      </CardActionArea>
      <CardActions sx={{ justifyContent: 'space-between', px: 2, pb: 2 }}>
        <Typography variant="subtitle1">{money(product.price, product.currency)}</Typography>
        {product.status === 'ACTIVE' ? (
          <Button
            variant="contained"
            size="small"
            startIcon={<AddShoppingCartIcon />}
            onClick={() => onAdd(product)}
          >
            Add
          </Button>
        ) : (
          <Typography variant="body2" color="error">
            No longer available
          </Typography>
        )}
      </CardActions>
    </Card>
  );
}
