import { createContext, useContext, useState, useEffect, useCallback } from 'react';
import api from '../services/api';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [loading, setLoading] = useState(true);

  const resolveUserMedia = useCallback(async (userData) => {
    if (!userData?.profilePictureId) return userData;
    try {
      const mediaResponse = await api.get(`/user/files/${userData.profilePictureId}`);
      return { ...userData, profilePictureUrl: mediaResponse.data.data?.url || null };
    } catch (error) {
      return { ...userData, profilePictureUrl: null };
    }
  }, []);

  const fetchUser = useCallback(async () => {
    try {
      const response = await api.get('/auth/me');
      const userData = response.data.data;
      const resolvedUser = await resolveUserMedia(userData);
      setUser(resolvedUser);
    } catch (error) {
      sessionStorage.clear();
      setUser(null);
    } finally {
      setLoading(false);
    }
  }, [resolveUserMedia]);

  useEffect(() => {
    fetchUser();
  }, [fetchUser]);

  const login = useCallback(async (credentials) => {
    const response = await api.post('/auth/login', credentials);
    const { user: userData, accessToken, csrfToken } = response.data.data;
    if (userData.requiresRoleSelection) {
      sessionStorage.setItem('accessToken', accessToken);
      sessionStorage.setItem('csrfToken', csrfToken);
      setUser(userData);
      return { requiresRoleSelection: true, dashboardRoute: userData.dashboardRoute };
    }
    sessionStorage.setItem('accessToken', accessToken);
    sessionStorage.setItem('csrfToken', csrfToken);
    const currentUserResponse = await api.get('/auth/me');
    const currentUser = currentUserResponse.data.data || userData;
    const resolvedUser = await resolveUserMedia({ ...userData, ...currentUser });
    setUser(resolvedUser);
    return { requiresRoleSelection: false, dashboardRoute: userData.dashboardRoute };
  }, [resolveUserMedia]);

  const completeExternalLogin = useCallback(async (userData) => {
    const resolvedUser = await resolveUserMedia(userData);
    setUser(resolvedUser);
    return resolvedUser;
  }, [resolveUserMedia]);

  const register = useCallback(async (data, endpoint) => {
    const response = await api.post(endpoint, data);
    return response.data;
  }, []);

  const logout = useCallback(async () => {
    try {
      const csrfToken = sessionStorage.getItem('csrfToken');
      await api.post('/auth/logout', null, {
        headers: { 'X-CSRF-Token': csrfToken, 'Origin': window.location.origin }
      });
    } catch (error) {
      console.error('Logout failed', error);
    } finally {
      sessionStorage.clear();
      setUser(null);
    }
  }, []);

  const refreshSession = useCallback(async () => {
    try {
      const csrfToken = sessionStorage.getItem('csrfToken');
      const response = await api.post('/auth/refresh', null, {
        headers: { 'X-CSRF-Token': csrfToken, 'Origin': window.location.origin }
      });
      const { accessToken, csrfToken: newCsrfToken } = response.data.data;
      sessionStorage.setItem('accessToken', accessToken);
      sessionStorage.setItem('csrfToken', newCsrfToken);
      return true;
    } catch (error) {
      sessionStorage.clear();
      setUser(null);
      return false;
    }
  }, []);

  const updateUser = useCallback((updates) => {
    setUser(prev => prev ? { ...prev, ...updates } : null);
  }, []);

  const value = {
    user,
    loading,
    login,
    completeExternalLogin,
    register,
    logout,
    refreshSession,
    updateUser,
    isAuthenticated: !!user && !!sessionStorage.getItem('accessToken')
  };

  return (
    <AuthContext.Provider value={value}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error('useAuth must be used within an AuthProvider');
  }
  return context;
}