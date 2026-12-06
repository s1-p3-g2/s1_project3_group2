import { Platform } from 'react-native';
import * as SecureStore from 'expo-secure-store';

const ACCESS_TOKEN_KEY = 'rate-my-duck.access-token';

function readWebToken(): string | null {
  if (typeof window === 'undefined') {
    return null;
  }

  try {
    return window.localStorage.getItem(ACCESS_TOKEN_KEY);
  } catch {
    return null;
  }
}

let accessToken: string | null =
    Platform.OS === 'web' ? readWebToken() : null;

let initialization: Promise<void> | null = null;
let pendingWrite: Promise<void> = Promise.resolve();
let tokenVersion = 0;

/**
 * Loads the native token before application screens render.
 * Web tokens are already loaded synchronously.
 */
export function initializeAccessToken(): Promise<void> {
  if (Platform.OS === 'web') {
    return Promise.resolve();
  }

  if (!initialization) {
    const versionAtStart = tokenVersion;

    initialization = SecureStore.getItemAsync(ACCESS_TOKEN_KEY)
        .then((storedToken) => {
          // A newer login or logout takes precedence over this stored value.
          if (tokenVersion === versionAtStart) {
            accessToken = storedToken;
          }
        })
        .catch((error: unknown) => {
          initialization = null;
          throw error;
        });
  }

  return initialization;
}

/**
 * Updates the in-memory token immediately and persists the change.
 * Pass null to clear the token.
 */
export function setAccessToken(token: string | null): Promise<void> {
  accessToken = token;
  tokenVersion += 1;

  if (Platform.OS === 'web') {
    if (typeof window !== 'undefined') {
      try {
        if (token !== null) {
          window.localStorage.setItem(ACCESS_TOKEN_KEY, token);
        } else {
          window.localStorage.removeItem(ACCESS_TOKEN_KEY);
        }
      } catch {
        // Preserve the existing in-memory fallback when web storage is unavailable.
      }
    }

    return Promise.resolve();
  }

  const write = pendingWrite.then(() => {
    if (token !== null) {
      return SecureStore.setItemAsync(ACCESS_TOKEN_KEY, token);
    }

    return SecureStore.deleteItemAsync(ACCESS_TOKEN_KEY);
  });

  // A failed write must not prevent later saves or logout cleanup.
  pendingWrite = write.catch(() => {});

  return write;
}

/**
 * Returns the cached application JWT without accessing persistent storage.
 */
export function getAccessToken(): string | null {
  return accessToken;
}