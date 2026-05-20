import React from 'react';
import './Loader.css';

const Loader = ({ message = 'Loading...' }) => (
  <div className="loader-container">
    <div className="loader-spinner"></div>
    <p className="loader-text">{message}</p>
  </div>
);

export default Loader;
