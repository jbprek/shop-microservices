import AddIcon from '@mui/icons-material/Add';
import FolderIcon from '@mui/icons-material/Folder';
import LabelIcon from '@mui/icons-material/Label';
import { Box, Button, Divider, IconButton, Paper, Stack, Tooltip, Typography } from '@mui/material';
import { Fragment, useMemo, useState } from 'react';

import { useCategories } from '../core/api';
import { useNotify } from '../core/notifications';
import { Spinner } from '../core/RequireRole';
import { PageHeader } from '../shell/PageHeader';
import { CategoryDialog } from './CategoryDialog';
import { flattenTree } from './categoryTree';

/**
 * The category tree. Products go into leaf categories; a category that already holds products cannot get
 * subcategories (the catalog service answers with an explanation).
 */
export function CategoriesPage() {
  const categories = useCategories();
  const notify = useNotify();
  const tree = useMemo(() => flattenTree(categories.data ?? []), [categories.data]);
  const [adding, setAdding] = useState(null);
  const hasChildren = (category) =>
    categories.data?.some((other) => other.parentId === category.id);

  return (
    <>
      <PageHeader title="Categories">
        <Button
          variant="contained"
          startIcon={<AddIcon />}
          onClick={() => setAdding({ parent: null })}
        >
          Top-level category
        </Button>
      </PageHeader>
      {categories.isPending ? (
        <Spinner />
      ) : (
        <Paper variant="outlined">
          {tree.length === 0 && (
            <Typography sx={{ p: 3, color: 'text.secondary' }}>
              No categories yet. Start with a top-level category.
            </Typography>
          )}
          {tree.map(({ category, depth }, index) => (
            <Fragment key={category.id}>
              {index > 0 && <Divider />}
              <Stack
                direction="row"
                spacing={1}
                sx={{ alignItems: 'center', py: 0.5, pr: 1, pl: 2 + depth * 3.5 }}
              >
                {hasChildren(category) ? (
                  <FolderIcon color="primary" />
                ) : (
                  <LabelIcon color="primary" />
                )}
                <Box sx={{ flex: 1 }}>{category.name}</Box>
                <Tooltip title="Add subcategory">
                  <IconButton
                    aria-label={`Add subcategory to ${category.name}`}
                    onClick={() => setAdding({ parent: category })}
                  >
                    <AddIcon />
                  </IconButton>
                </Tooltip>
              </Stack>
            </Fragment>
          ))}
        </Paper>
      )}
      {adding && (
        <CategoryDialog
          parent={adding.parent}
          onClose={() => setAdding(null)}
          onCreated={(category) => {
            setAdding(null);
            notify({ message: `${category.pathName} added`, severity: 'success' });
          }}
        />
      )}
    </>
  );
}
