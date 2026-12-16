import AddIcon from '@mui/icons-material/Add';
import BlockIcon from '@mui/icons-material/Block';
import EuroIcon from '@mui/icons-material/Euro';
import MoreVertIcon from '@mui/icons-material/MoreVert';
import {
  Box,
  Button,
  Chip,
  IconButton,
  LinearProgress,
  ListItemIcon,
  Menu,
  MenuItem,
  Paper,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TablePagination,
  TableRow,
  TextField,
  Typography,
} from '@mui/material';
import { useMemo, useState } from 'react';
import { useSearchParams } from 'react-router';

import { flattenTree } from '../categories/categoryTree';
import { PRODUCT_PAGE_SIZES, useCategories, useDiscontinue, useProducts } from '../core/api';
import { money } from '../core/format';
import { useNotify } from '../core/notifications';
import { ConfirmDialog } from '../shell/ConfirmDialog';
import { PageHeader } from '../shell/PageHeader';
import { PriceDialog } from './PriceDialog';
import { ProductDialog } from './ProductDialog';

/** The catalog's products: register, reprice, discontinue. Filter and page are in the URL. */
export function ProductsPage() {
  const [params, setParams] = useSearchParams();
  const categoryId = params.get('category');
  const page = Math.max(0, Number(params.get('page')) || 0);
  const size = PRODUCT_PAGE_SIZES.includes(Number(params.get('size')))
    ? Number(params.get('size'))
    : PRODUCT_PAGE_SIZES[0];

  const categories = useCategories();
  const products = useProducts({ categoryId, page, size });
  const discontinue = useDiscontinue();
  const notify = useNotify();
  const tree = useMemo(() => flattenTree(categories.data ?? []), [categories.data]);
  const [open, setOpen] = useState(null);
  const [menu, setMenu] = useState(null);

  const change = (next) =>
    setParams((current) => {
      const merged = new URLSearchParams(current);
      Object.entries(next).forEach(([name, value]) =>
        value === null ? merged.delete(name) : merged.set(name, value),
      );
      return merged;
    });
  const done = (message) => {
    setOpen(null);
    notify({ message, severity: 'success' });
  };

  return (
    <>
      <PageHeader title="Products">
        <Button
          variant="contained"
          startIcon={<AddIcon />}
          onClick={() => setOpen({ kind: 'register' })}
        >
          Register product
        </Button>
      </PageHeader>

      <TextField
        select
        label="Category"
        value={categoryId ?? ''}
        onChange={(event) => change({ category: event.target.value || null, page: null })}
        sx={{ minWidth: 280, mb: 2 }}
      >
        <MenuItem value="">All categories</MenuItem>
        {tree.map(({ category }) => (
          <MenuItem key={category.id} value={category.id}>
            {category.pathName}
          </MenuItem>
        ))}
      </TextField>

      <TableContainer component={Paper} variant="outlined">
        {products.isFetching && <LinearProgress />}
        <Table>
          <TableHead>
            <TableRow>
              <TableCell>Product</TableCell>
              <TableCell>Category</TableCell>
              <TableCell align="right">Price</TableCell>
              <TableCell>Status</TableCell>
              <TableCell />
            </TableRow>
          </TableHead>
          <TableBody>
            {products.data?.content.map((product) => (
              <TableRow key={product.id} hover>
                <TableCell>
                  {product.name}
                  <Typography variant="body2" color="text.secondary">
                    {product.sku}
                  </Typography>
                </TableCell>
                <TableCell>{product.categoryPathName}</TableCell>
                <TableCell align="right">{money(product.price, product.currency)}</TableCell>
                <TableCell>
                  {product.status === 'ACTIVE' ? (
                    <Chip size="small" color="success" label="Active" />
                  ) : (
                    <Chip size="small" label="Discontinued" />
                  )}
                </TableCell>
                <TableCell align="right">
                  {product.status === 'ACTIVE' && (
                    <IconButton
                      aria-label={`Actions for ${product.name}`}
                      onClick={(event) => setMenu({ anchor: event.currentTarget, product })}
                    >
                      <MoreVertIcon />
                    </IconButton>
                  )}
                </TableCell>
              </TableRow>
            ))}
            {products.data?.content.length === 0 && (
              <TableRow>
                <TableCell colSpan={5}>
                  <Box sx={{ color: 'text.secondary', py: 2 }}>No products in this category.</Box>
                </TableCell>
              </TableRow>
            )}
          </TableBody>
        </Table>
        {products.data && (
          <TablePagination
            component="div"
            count={products.data.totalElements}
            page={products.data.page}
            rowsPerPage={products.data.size}
            rowsPerPageOptions={PRODUCT_PAGE_SIZES}
            onPageChange={(_, next) => change({ page: next ? String(next) : null })}
            onRowsPerPageChange={(event) =>
              change({
                page: null,
                size:
                  Number(event.target.value) === PRODUCT_PAGE_SIZES[0] ? null : event.target.value,
              })
            }
          />
        )}
      </TableContainer>

      <Menu anchorEl={menu?.anchor} open={menu !== null} onClose={() => setMenu(null)}>
        <MenuItem
          onClick={() => {
            setOpen({ kind: 'price', product: menu.product });
            setMenu(null);
          }}
        >
          <ListItemIcon>
            <EuroIcon fontSize="small" />
          </ListItemIcon>
          Change price
        </MenuItem>
        <MenuItem
          onClick={() => {
            setOpen({ kind: 'discontinue', product: menu.product });
            setMenu(null);
          }}
        >
          <ListItemIcon>
            <BlockIcon fontSize="small" />
          </ListItemIcon>
          Discontinue
        </MenuItem>
      </Menu>

      {open?.kind === 'register' && (
        <ProductDialog
          categories={categories.data ?? []}
          onClose={() => setOpen(null)}
          onRegistered={(product) => done(`${product.name} registered`)}
        />
      )}
      {open?.kind === 'price' && (
        <PriceDialog
          product={open.product}
          onClose={() => setOpen(null)}
          onChanged={(product) => done(`New price of ${product.name} saved`)}
        />
      )}
      {open?.kind === 'discontinue' && (
        <ConfirmDialog
          open
          title="Discontinue product?"
          message={`${open.product.name} (${open.product.sku}) can no longer be ordered. This cannot be undone.`}
          confirm="Discontinue"
          busy={discontinue.isPending}
          onClose={() => setOpen(null)}
          onConfirm={() =>
            discontinue.mutate(open.product.id, {
              onSuccess: (product) => done(`${product.name} discontinued`),
            })
          }
        />
      )}
    </>
  );
}
