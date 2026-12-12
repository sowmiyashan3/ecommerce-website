import React, { useState } from 'react';

export const PLACEHOLDER_IMAGE = '/images/placeholder.svg';

/**
 * Shows a product photo, or a neutral placeholder if the product has no image
 * or the URL is broken.
 */
const ProductImage = ({ src, alt, className = '' }) => {
  const [failed, setFailed] = useState(false);
  const url = !src || failed ? PLACEHOLDER_IMAGE : src;
  return (
    <img
      src={url}
      alt={alt || 'Product image'}
      loading="lazy"
      onError={() => setFailed(true)}
      className={`object-contain ${className}`}
    />
  );
};

export default ProductImage;
