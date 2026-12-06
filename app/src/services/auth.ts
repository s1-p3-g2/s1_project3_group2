import {Platform} from 'react-native';
import * as SecureStore from 'expo-secure-store';
import {ACCESS_TOKEN_KEY} from './service-constants';

export {ACCESS_TOKEN_KEY} from './service-constants';
let accessToken: string | null = null;

export async function loadAccessToken(): Promise<string | null> {
  try {
    if (Platform.OS === 'web') {
      accessToken = window.localStorage.getItem(ACCESS_TOKEN_KEY);
    } else {
      accessToken = await SecureStore.getItemAsync(ACCESS_TOKEN_KEY);
    }
  } catch {
    accessToken = null;
  }

  return accessToken
}

export async function setAccessToken(token: string | null): Promise<void> {
  accessToken = token;

  if (Platform.OS === 'web') {
    if (token) {
      window.localStorage.setItem(ACCESS_TOKEN_KEY, token);
    } else {
      window.localStorage.removeItem(ACCESS_TOKEN_KEY);
    }
    return;
  }

  if (token) {
    await SecureStore.setItemAsync(ACCESS_TOKEN_KEY, token);
  } else {
    await SecureStore.deleteItemAsync(ACCESS_TOKEN_KEY);
  }
}

export function getAccessToken(): string | null {
  return accessToken;
}
