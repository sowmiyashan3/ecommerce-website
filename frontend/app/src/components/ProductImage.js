import React, { useState } from 'react';

export const PLACEHOLDER_IMAGE = '/images/placeholder.svg';

// Product image with a placeholder if missing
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
