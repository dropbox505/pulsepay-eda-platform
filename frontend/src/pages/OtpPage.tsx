import React from 'react';
import { Navigate } from 'react-router-dom';

// OTP flow is handled inside LoginPage as a two-step form.
// This page redirects to login if accessed directly.
const OtpPage: React.FC = () => <Navigate to="/login" replace />;

export default OtpPage;
