import { useState } from 'react';

const baseStyles = {
  width: 48,
  height: 48,
  objectFit: 'contain',
  flexShrink: 0
};

const blendStyles = {
  default: { mixBlendMode: 'multiply' },
  nav: { mixBlendMode: 'multiply' },
  splash: { filter: 'invert(1)', mixBlendMode: 'screen' },
  auth: { filter: 'invert(1)', mixBlendMode: 'screen' }
};

export default function Logo({ variant = 'default', className = '' }) {
  const [imgError, setImgError] = useState(false);

  const combinedStyle = {
    ...baseStyles,
    ...blendStyles[variant],
    ...(className ? {} : {})
  };

  if (imgError) {
    return (
      <div className={`d-flex align-items-center justify-content-center ${className}`} style={baseStyles}>
        <span className="fw-bold text-primary fs-3">OMSeek</span>
      </div>
    );
  }

  return (
    <img
      src="/logo.jpg"
      alt="OMSeek logo"
      className={className}
      style={combinedStyle}
      onError={() => setImgError(true)}
    />
  );
}