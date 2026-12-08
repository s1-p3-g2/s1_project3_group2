import { router, useFocusEffect } from 'expo-router';
import { useCallback, useState } from 'react';
import { ThemedText } from '@/components/themed-text';
import { ThemedView } from '@/components/themed-view';
import { getAccessToken, setAccessToken } from '@/services/auth';

import LeaderboardScreen from '../leaderboard';

const API_BASE_URL = process.env.EXPO_PUBLIC_API_URL ?? 'http://localhost:8080';

type HomeStatus = 'checking' | 'ready' | 'error';

export default function HomeScreen() {
  const [status, setStatus] = useState<HomeStatus>('checking');

  useFocusEffect(
      useCallback(() => {
        setStatus('checking');

        const token = getAccessToken();
        if (!token) {
          router.replace('/login');
          return;
        }

        const controller = new AbortController();

        async function checkSignIn() {
          let timedOut = false;

          const timeoutId = setTimeout(() => {
            timedOut = true;
            controller.abort();
          }, 10_000);

          try {
            const response = await fetch(`${API_BASE_URL}/api/me`, {
              headers: { Authorization: `Bearer ${token}` },
              credentials: 'omit',
              redirect: 'error',
              cache: 'no-store',
              signal: controller.signal,
            });

            if (controller.signal.aborted || getAccessToken() !== token) {
              return;
            }

            if (response.status === 401) {
              await setAccessToken(null);

              if (getAccessToken() !== null) {
                return;
              }

              router.replace('/login');
              return;
            }

            setStatus(response.ok ? 'ready' : 'error');
          } catch {
            // Abort caused by component cleanup is normal.
            // A timeout should show the error state.
            if (!controller.signal.aborted || timedOut) {
              setStatus('error');
            }
          } finally {
            clearTimeout(timeoutId);
          }
        }

        void checkSignIn();
        return () => controller.abort();
      }, [])
  );

  if (status === 'ready') {
    return <LeaderboardScreen />;
  }

  return (
      <ThemedView style={{ flex: 1, alignItems: 'center', justifyContent: 'center' }}>
        <ThemedText>
          {status === 'checking'
              ? 'Checking sign-in…'
              : 'Could not verify your account. Try signing in again.'}
        </ThemedText>
      </ThemedView>
  );
}