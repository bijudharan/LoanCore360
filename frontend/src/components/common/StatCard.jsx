import React from 'react';

const TYPE_COLOR = {
  default: '#475569',
  success: '#059669',
  warning: '#d97706',
  danger:  '#dc2626',
};

const StatCard = ({ label, value, change, type = 'default', icon }) => {
  const color = TYPE_COLOR[type] || TYPE_COLOR.default;
  return (
    <div className={`stat-card ${type}`}>
      <div className="flex-between">
        <div>
          <div className="stat-label">{label}</div>
          <div className="stat-value">{value}</div>
          {change && <div className="stat-change">{change}</div>}
        </div>
        {icon && (
          <div
            aria-hidden="true"
            style={{
              display: 'inline-flex',
              alignItems: 'center',
              justifyContent: 'center',
              width: 44,
              height: 44,
              borderRadius: 12,
              background: `${color}1A`,
              color,
              flexShrink: 0,
            }}
          >
            {icon}
          </div>
        )}
      </div>
    </div>
  );
};

export default StatCard;
