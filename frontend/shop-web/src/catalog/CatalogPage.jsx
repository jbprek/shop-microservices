import SearchOffIcon from '@mui/icons-material/SearchOff';
import {
  Box,
  LinearProgress,
  List,
  ListItemButton,
  ListItemText,
  Paper,
  TablePagination,
  Typography,
} from '@mui/material';
import { useMemo } from 'react';
import { Link as RouterLink, useSearchParams } from 'react-router';

import { PRODUCT_PAGE_SIZES, useCategories, useProducts } from '../core/api';
import { Spinner } from '../core/RequireRole';
import { Empty } from '../shell/Empty';
import { flattenTree } from './categoryTree';
import { ProductCard } from './ProductCard';
import { useAddToCart } from './useAddToCart';

/** The shop window: categories on the left, the products of the chosen category (and those below it) on the right. */
export function CatalogPage() {
  const [params, setParams] = useSearchParams();
  const categoryId = params.get('category');
  const page = Math.max(0, Number(params.get('page')) || 0);
  const size = PRODUCT_PAGE_SIZES.includes(Number(params.get('size')))
    ? Number(params.get('size'))
    : PRODUCT_PAGE_SIZES[0];

  const categories = useCategories();
  const products = useProducts({ categoryId, page, size });
  const addToCart = useAddToCart();
  const tree = useMemo(() => flattenTree(categories.data ?? []), [categories.data]);
  const title =
    categories.data?.find((category) => category.id === categoryId)?.pathName ?? 'All products';

  const change = (next) =>
    setParams((current) => {
      const merged = new URLSearchParams(current);
      Object.entries(next).forEach(([name, value]) =>
        value === null ? merged.delete(name) : merged.set(name, value),
      );
      return merged;
    });

  return (
    <Box sx={{ display: 'grid', gridTemplateColumns: { xs: '1fr', md: '260px 1fr' }, gap: 3 }}>
      <Paper
        variant="outlined"
        component="nav"
        aria-label="Categories"
        sx={{
          position: { md: 'sticky' },
          top: { md: 88 },
          alignSelf: 'start',
          maxHeight: { xs: 240, md: 'calc(100vh - 112px)' },
          overflow: 'auto',
        }}
      >
        <List dense>
          <ListItemButton component={RouterLink} to="/" selected={!categoryId}>
            <ListItemText primary="All products" />
          </ListItemButton>
          {tree.map(({ category, depth }) => (
            <ListItemButton
              key={category.id}
              component={RouterLink}
              to={`/?category=${category.id}`}
              selected={category.id === categoryId}
              sx={{ pl: 2 + depth * 2 }}
            >
              <ListItemText primary={category.name} />
            </ListItemButton>
          ))}
        </List>
      </Paper>

      <Box component="section">
        <Typography variant="h1">{title}</Typography>
        {products.isPending ? (
          <Spinner />
        ) : products.isError ? (
          <Empty icon={<SearchOffIcon />}>The catalog is not available right now.</Empty>
        ) : products.data.content.length === 0 ? (
          <Empty icon={<SearchOffIcon />}>No products here yet.</Empty>
        ) : (
          <>
            {products.isPlaceholderData && <LinearProgress sx={{ mb: 1 }} />}
            <Box
              sx={{
                display: 'grid',
                gridTemplateColumns: 'repeat(auto-fill, minmax(220px, 1fr))',
                gap: 2,
              }}
            >
              {products.data.content.map((product) => (
                <ProductCard key={product.id} product={product} onAdd={addToCart} />
              ))}
            </Box>
            <TablePagination
              component="div"
              count={products.data.totalElements}
              page={products.data.page}
              rowsPerPage={products.data.size}
              rowsPerPageOptions={PRODUCT_PAGE_SIZES}
              labelRowsPerPage="Per page"
              onPageChange={(_, next) => change({ page: next ? String(next) : null })}
              onRowsPerPageChange={(event) =>
                change({
                  page: null,
                  size:
                    Number(event.target.value) === PRODUCT_PAGE_SIZES[0]
                      ? null
                      : event.target.value,
                })
              }
            />
          </>
        )}
      </Box>
    </Box>
  );
}
