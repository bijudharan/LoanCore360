import React from 'react';
import { Inbox } from 'lucide-react';

const EmptyState = ({ icon, title = 'No data found', message }) => {
  return (
    <div
      style={{
        textAlign: 'center',
        padding: '56px 20px',
        color: '#64748b',
      }}
    >
      <div
        style={{
          display: 'inline-flex',
          alignItems: 'center',
          justifyContent: 'center',
          width: 64,
          height: 64,
          borderRadius: 16,
          background: '#f1f5f9',
          color: '#94a3b8',
          marginBottom: 16,
        }}
      >
        {icon || <Inbox size={28} strokeWidth={1.6} />}
      </div>
      <h3 style={{ fontSize: 16, color: '#1e293b', margin: 0 }}>{title}</h3>
      {message && (
        <p style={{ fontSize: 14, marginTop: 6, maxWidth: 420, marginInline: 'auto' }}>
          {message}
        </p>
      )}
    </div>
  );
};

export default EmptyState;
