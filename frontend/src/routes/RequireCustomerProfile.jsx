import React from 'react';
import { Navigate, useLocation } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import Loader from '../components/common/Loader';

const RequireCustomerProfile = ({ children }) => {
  const { customerId, loading } = useAuth();
  const location = useLocation();

  if (loading) return <Loader message="Loading..." />;

  if (!customerId) {
    return (
      <Navigate
        to="/customer/dashboard"
        state={{ profileRequired: true, from: location.pathname }}
        replace
      />
    );
  }

  return children;
};

export default RequireCustomerProfile;
