const ACCESS_TOKEN_KEY = 'rate-my-duck.access-token';

function readStoredToken(): string | null {
  if (typeof window === 'undefined') {
    return null;
  }

  try {
    return window.localStorage.getItem(ACCESS_TOKEN_KEY);
  } catch {
    // Storage can be unavailable in private browsing or restricted webviews.
    return null;
  }
}

let accessToken: string | null = readStoredToken();

export function setAccessToken(token: string | null) {
  accessToken = token;

  if (typeof window === 'undefined') {
    return;
  }

  try {
    if (token) {
      window.localStorage.setItem(ACCESS_TOKEN_KEY, token);
    } else {
      window.localStorage.removeItem(ACCESS_TOKEN_KEY);
    }
  } catch {
    // Keep the in-memory token working if persistent storage is unavailable.
  }
}

export function getAccessToken() {
  return accessToken;
}
