import Inventory2Icon from '@mui/icons-material/Inventory2';
import { Box } from '@mui/material';
import { useState } from 'react';

/**
 * The product's picture, or a placeholder when it has none or it does not load.
 *
 * @param {{ url: string | null, alt: string, iconSize?: number }} props
 */
export function ProductImage({ url, alt, iconSize = 56 }) {
  const [failed, setFailed] = useState(false);
  return (
    <Box
      sx={{
        aspectRatio: '4 / 3',
        bgcolor: 'grey.100',
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'center',
        overflow: 'hidden',
      }}
    >
      {url && !failed ? (
        <img
          src={url}
          alt={alt}
          loading="lazy"
          onError={() => setFailed(true)}
          style={{ width: '100%', height: '100%', objectFit: 'cover' }}
        />
      ) : (
        <Inventory2Icon sx={{ fontSize: iconSize, color: 'grey.400' }} />
      )}
    </Box>
  );
}
