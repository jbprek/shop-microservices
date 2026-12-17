import BadgeIcon from '@mui/icons-material/Badge';
import LogoutIcon from '@mui/icons-material/Logout';
import ManageAccountsIcon from '@mui/icons-material/ManageAccounts';
import StorefrontIcon from '@mui/icons-material/Storefront';
import {
  AppBar,
  Box,
  Button,
  Drawer,
  List,
  ListItemButton,
  ListItemIcon,
  ListItemText,
  ListSubheader,
  Menu,
  MenuItem,
  Toolbar,
  Typography,
} from '@mui/material';
import { Suspense, useState } from 'react';
import { NavLink, Outlet } from 'react-router';

import { Spinner } from '../core/RequireRole';
import { useSession } from '../core/session';
import { APP_NAME, NAV } from './nav';

const NAV_WIDTH = 220;

/**
 * Staff layout: toolbar with the signed-in user, navigation on the left (for users with the app's role).
 *
 * @param {{ role: import('../core/roles').Role }} props the role the app is for
 */
export function Shell({ role }) {
  const session = useSession();
  const [menuAnchor, setMenuAnchor] = useState(null);
  const showNav = session.hasRole(role);

  return (
    <Box sx={{ display: 'flex', minHeight: '100vh' }}>
      <AppBar
        position="fixed"
        color="inherit"
        elevation={0}
        sx={{ borderBottom: 1, borderColor: 'divider', zIndex: (theme) => theme.zIndex.drawer + 1 }}
      >
        <Toolbar sx={{ gap: 1 }}>
          <StorefrontIcon color="primary" />
          <Typography variant="h6" component="span" sx={{ flex: 1 }}>
            {APP_NAME}
          </Typography>
          {session.authenticated && (
            <>
              <Button
                color="inherit"
                startIcon={<BadgeIcon />}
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
          )}
        </Toolbar>
      </AppBar>

      {showNav && (
        <Drawer
          variant="permanent"
          sx={{
            width: NAV_WIDTH,
            flexShrink: 0,
            '& .MuiDrawer-paper': { width: NAV_WIDTH, boxSizing: 'border-box' },
          }}
        >
          <Toolbar />
          {NAV.map((group, index) => (
            <List
              key={index}
              subheader={group.heading && <ListSubheader>{group.heading}</ListSubheader>}
            >
              {group.items.map(({ path, label, icon: Icon }) => (
                <ListItemButton
                  key={path}
                  component={NavLink}
                  to={path}
                  sx={{ '&.active': { bgcolor: 'action.selected' } }}
                >
                  <ListItemIcon>
                    <Icon />
                  </ListItemIcon>
                  <ListItemText primary={label} />
                </ListItemButton>
              ))}
            </List>
          ))}
        </Drawer>
      )}

      <Box component="main" sx={{ flex: 1, minWidth: 0, p: 3 }}>
        <Toolbar />
        <Suspense fallback={<Spinner />}>
          <Outlet />
        </Suspense>
      </Box>
    </Box>
  );
}
