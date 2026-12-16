import AccountCircleIcon from '@mui/icons-material/AccountCircle';
import LogoutIcon from '@mui/icons-material/Logout';
import ManageAccountsIcon from '@mui/icons-material/ManageAccounts';
import ReceiptLongIcon from '@mui/icons-material/ReceiptLong';
import ShoppingCartIcon from '@mui/icons-material/ShoppingCart';
import StorefrontIcon from '@mui/icons-material/Storefront';
import {
  AppBar,
  Badge,
  Box,
  Button,
  Container,
  IconButton,
  ListItemIcon,
  Menu,
  MenuItem,
  Toolbar,
  Typography,
} from '@mui/material';
import { Suspense, useState } from 'react';
import { Link as RouterLink, Outlet, useNavigate } from 'react-router';

import { useCart } from '../cart/cart';
import { Spinner } from '../core/RequireRole';
import { useSession } from '../core/session';

/** Toolbar with the cart and the account menu; the pages below. */
export function Shell() {
  const session = useSession();
  const cart = useCart();
  const navigate = useNavigate();
  const [menuAnchor, setMenuAnchor] = useState(null);

  const go = (path) => {
    setMenuAnchor(null);
    void navigate(path);
  };

  return (
    <>
      <AppBar
        position="sticky"
        color="inherit"
        elevation={0}
        sx={{ borderBottom: 1, borderColor: 'divider' }}
      >
        <Toolbar sx={{ gap: 1 }}>
          <Button component={RouterLink} to="/" color="inherit" startIcon={<StorefrontIcon />}>
            <Typography variant="h6" component="span">
              Shop
            </Typography>
          </Button>
          <Box sx={{ flex: 1 }} />
          <IconButton component={RouterLink} to="/cart" aria-label={`Cart, ${cart.count} items`}>
            <Badge badgeContent={cart.count} color="primary" max={99}>
              <ShoppingCartIcon />
            </Badge>
          </IconButton>
          {session.authenticated ? (
            <>
              <Button
                color="inherit"
                startIcon={<AccountCircleIcon />}
                onClick={(event) => setMenuAnchor(event.currentTarget)}
              >
                {session.username}
              </Button>
              <Menu
                anchorEl={menuAnchor}
                open={menuAnchor !== null}
                onClose={() => setMenuAnchor(null)}
                anchorOrigin={{ vertical: 'bottom', horizontal: 'right' }}
                transformOrigin={{ vertical: 'top', horizontal: 'right' }}
              >
                <MenuItem onClick={() => go('/orders')}>
                  <ListItemIcon>
                    <ReceiptLongIcon fontSize="small" />
                  </ListItemIcon>
                  My orders
                </MenuItem>
                <MenuItem component="a" href={session.accountUrl} target="_blank" rel="noopener">
                  <ListItemIcon>
                    <ManageAccountsIcon fontSize="small" />
                  </ListItemIcon>
                  Account settings
                </MenuItem>
                <MenuItem onClick={session.logout}>
                  <ListItemIcon>
                    <LogoutIcon fontSize="small" />
                  </ListItemIcon>
                  Sign out
                </MenuItem>
              </Menu>
            </>
          ) : (
            <>
              <Button color="inherit" onClick={() => session.login()} disabled={session.loading}>
                Sign in
              </Button>
              <Button
                variant="contained"
                onClick={() => session.signUp()}
                disabled={session.loading}
              >
                Sign up
              </Button>
            </>
          )}
        </Toolbar>
      </AppBar>
      <Container component="main" maxWidth="lg" sx={{ py: 3 }}>
        <Suspense fallback={<Spinner />}>
          <Outlet />
        </Suspense>
      </Container>
    </>
  );
}
