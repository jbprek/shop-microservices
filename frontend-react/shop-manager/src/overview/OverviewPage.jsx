import ArrowForwardIcon from '@mui/icons-material/ArrowForward';
import CancelIcon from '@mui/icons-material/Cancel';
import DoneAllIcon from '@mui/icons-material/DoneAll';
import HourglassTopIcon from '@mui/icons-material/HourglassTop';
import ReportIcon from '@mui/icons-material/Report';
import TaskAltIcon from '@mui/icons-material/TaskAlt';
import {
  Box,
  Button,
  Card,
  CardActionArea,
  CardContent,
  Divider,
  Paper,
  Stack,
  Typography,
} from '@mui/material';
import { Fragment } from 'react';
import { Link as RouterLink } from 'react-router';

import { ORDER_STATUSES, useOrderCounts, useOrderSearch } from '../core/api';
import { dateTime, money } from '../core/format';
import { STATUS_COLOR, STATUS_HINT, STATUS_LABEL } from '../orders/status';
import { StatusChip } from '../orders/StatusChip';
import { PageHeader } from '../shell/PageHeader';

const ICON = {
  PLACED: HourglassTopIcon,
  CONFIRMED: TaskAltIcon,
  COMPLETED: DoneAllIcon,
  REJECTED: ReportIcon,
  CANCELLED: CancelIcon,
};

/** Orders per status at a glance, and the latest orders. */
export function OverviewPage() {
  const counts = useOrderCounts();
  const latest = useOrderSearch({ size: 8 });

  return (
    <>
      <PageHeader title="Overview" />
      <Box
        sx={{
          display: 'grid',
          gridTemplateColumns: 'repeat(auto-fill, minmax(190px, 1fr))',
          gap: 2,
        }}
      >
        {ORDER_STATUSES.map((status) => {
          const Icon = ICON[status];
          const color = STATUS_COLOR[status];
          return (
            <Card key={status}>
              <CardActionArea
                component={RouterLink}
                to={`/orders?status=${status}`}
                sx={{ height: '100%' }}
              >
                <CardContent>
                  <Stack direction="row" spacing={1} sx={{ alignItems: 'center' }}>
                    <Icon color={color === 'default' ? 'disabled' : color} />
                    <Typography variant="subtitle2">{STATUS_LABEL[status]}</Typography>
                  </Stack>
                  <Typography
                    variant="h3"
                    sx={{ my: 1 }}
                    aria-label={`${STATUS_LABEL[status]} orders`}
                  >
                    {counts.data?.[status] ?? '–'}
                  </Typography>
                  <Typography variant="body2" color="text.secondary">
                    {STATUS_HINT[status]}
                  </Typography>
                </CardContent>
              </CardActionArea>
            </Card>
          );
        })}
      </Box>

      <Stack direction="row" sx={{ alignItems: 'center', mt: 4, mb: 1 }}>
        <Typography variant="h2" sx={{ flex: 1 }}>
          Latest orders
        </Typography>
        <Button component={RouterLink} to="/orders" endIcon={<ArrowForwardIcon />}>
          All orders
        </Button>
      </Stack>
      <Paper variant="outlined">
        {latest.data?.content.length === 0 && (
          <Typography sx={{ p: 3, color: 'text.secondary' }}>No orders yet.</Typography>
        )}
        {latest.data?.content.map((order, index) => (
          <Fragment key={order.id}>
            {index > 0 && <Divider />}
            <Box
              component={RouterLink}
              to={`/orders?selected=${order.id}`}
              sx={{
                display: 'grid',
                gridTemplateColumns: '120px 1fr 170px 110px',
                alignItems: 'center',
                gap: 1.5,
                px: 2,
                py: 1.25,
                color: 'inherit',
                textDecoration: 'none',
                '&:hover': { bgcolor: 'action.hover' },
              }}
            >
              <span>
                <StatusChip status={order.status} />
              </span>
              <span>{order.customerName ?? order.customerId}</span>
              <Typography variant="body2" color="text.secondary">
                {dateTime(order.placedAt, 'short')}
              </Typography>
              <Box sx={{ textAlign: 'right' }}>{money(order.total, order.currency)}</Box>
            </Box>
          </Fragment>
        ))}
      </Paper>
    </>
  );
}
