import AccountTreeIcon from '@mui/icons-material/AccountTree';
import DashboardIcon from '@mui/icons-material/Dashboard';
import ReceiptLongIcon from '@mui/icons-material/ReceiptLong';
import SellIcon from '@mui/icons-material/Sell';
import WarehouseIcon from '@mui/icons-material/Warehouse';

export const APP_NAME = 'Shop · Manager';

/**
 * @type {{ heading?: string, items: { path: string, label: string, icon: import('@mui/icons-material').SvgIconComponent }[] }[]}
 */
export const NAV = [
  {
    items: [
      { path: '/overview', label: 'Overview', icon: DashboardIcon },
      { path: '/orders', label: 'Orders', icon: ReceiptLongIcon },
    ],
  },
  {
    heading: 'Catalog',
    items: [
      { path: '/products', label: 'Products', icon: SellIcon },
      { path: '/categories', label: 'Categories', icon: AccountTreeIcon },
      { path: '/stock', label: 'Stock', icon: WarehouseIcon },
    ],
  },
];
