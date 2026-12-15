import { createSlice, PayloadAction } from '@reduxjs/toolkit';
import type { AuthState, UserInfo } from '../types';

interface SetCredentialsPayload {
  user: UserInfo;
  token: string;
}

const TOKEN_KEY = 'eda_auth_token';
const USER_KEY  = 'eda_auth_user';

function jwtExpiry(token: string): number | null {
  try {
    const payload = JSON.parse(atob(token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')));
    return typeof payload.exp === 'number' ? payload.exp * 1000 : null;
  } catch {
    return null;
  }
}

// Load persisted state from localStorage; silently drops expired tokens
function loadPersistedAuth(): Partial<AuthState> {
  try {
    const token    = localStorage.getItem(TOKEN_KEY);
    const userJson = localStorage.getItem(USER_KEY);
    if (token && userJson) {
      const expiry = jwtExpiry(token);
      if (expiry !== null && Date.now() >= expiry) {
        localStorage.removeItem(TOKEN_KEY);
        localStorage.removeItem(USER_KEY);
        return {};
      }
      const user = JSON.parse(userJson) as UserInfo;
      return { token, user, isAuthenticated: true };
    }
  } catch {
    // ignore parse errors
  }
  return {};
}

const persisted = loadPersistedAuth();

const initialState: AuthState = {
  user: persisted.user ?? null,
  token: persisted.token ?? null,
  isAuthenticated: persisted.isAuthenticated ?? false,
  loading: false,
};

const authSlice = createSlice({
  name: 'auth',
  initialState,
  reducers: {
    setCredentials(state, action: PayloadAction<SetCredentialsPayload>) {
      state.user = action.payload.user;
      state.token = action.payload.token;
      state.isAuthenticated = true;
      state.loading = false;
      // Persist to localStorage
      localStorage.setItem(TOKEN_KEY, action.payload.token);
      localStorage.setItem(USER_KEY, JSON.stringify(action.payload.user));
    },
    logout(state) {
      state.user = null;
      state.token = null;
      state.isAuthenticated = false;
      state.loading = false;
      localStorage.removeItem(TOKEN_KEY);
      localStorage.removeItem(USER_KEY);
    },
    setLoading(state, action: PayloadAction<boolean>) {
      state.loading = action.payload;
    },
  },
});

export const { setCredentials, logout, setLoading } = authSlice.actions;
export default authSlice.reducer;
