import React from 'react';
import { useNavigate } from 'react-router-dom';

const Unauthorized = () => {
  const navigate = useNavigate();
  return (
    <div style={{ textAlign: 'center', padding: '100px 20px' }}>
      <h1 style={{ fontSize: 80, color: '#dc2626' }}>403</h1>
      <h2 style={{ marginBottom: 12 }}>Access Denied</h2>
      <p style={{ color: '#64748b', marginBottom: 24 }}>
        You don't have permission to view this page.
      </p>
      <button className="btn btn-primary" onClick={() => navigate(-1)}>
        Go Back
      </button>
    </div>
  );
};

export default Unauthorized;
