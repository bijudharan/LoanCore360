import React from 'react';
import { Navigate } from 'react-router-dom';

// The dedicated /change-password page was folded into /profile so
// every user finds the form in one canonical place. This redirect
// keeps any existing links / bookmarks working.
const ChangePassword = () => <Navigate to="/profile" replace />;

export default ChangePassword;
