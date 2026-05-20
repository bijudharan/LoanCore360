import React from 'react';
import { getStatusBadgeClass } from '../../utils/helpers';

const Badge = ({ status, label }) => (
  <span className={`badge ${getStatusBadgeClass(status)}`}>
    {label || status}
  </span>
);

export default Badge;
