import { useDispatch, useSelector } from 'react-redux';
import type { RootState, AppDispatch } from '../store';
import { setCredentials, logout, setLoading } from '../store/authSlice';
import type { UserInfo } from '../types';

export function useAuth() {
  const dispatch = useDispatch<AppDispatch>();
  const { user, token, isAuthenticated, loading } = useSelector(
    (state: RootState) => state.auth
  );

  const login = (user: UserInfo, token: string) => {
    dispatch(setCredentials({ user, token }));
  };

  const logoutUser = () => {
    dispatch(logout());
  };

  const setAuthLoading = (val: boolean) => {
    dispatch(setLoading(val));
  };

  const isAdmin = user?.roles?.includes('ROLE_ADMIN') ?? false;
  const isCustomer = user?.roles?.includes('ROLE_CUSTOMER') ?? false;
  const fullName = user ? `${user.firstName} ${user.lastName}` : '';

  return {
    user,
    token,
    isAuthenticated,
    loading,
    isAdmin,
    isCustomer,
    fullName,
    login,
    logout: logoutUser,
    setLoading: setAuthLoading,
  };
}
