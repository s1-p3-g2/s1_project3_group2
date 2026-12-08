import { router, usePathname } from 'expo-router';
import { useEffect, useRef, useState } from 'react';
import {
  Tabs,
  TabList,
  TabTrigger,
  TabSlot,
  TabTriggerSlotProps,
} from 'expo-router/ui';
import { Pressable, View, StyleSheet } from 'react-native';

import { MaxContentWidth, Spacing } from '@/constants/theme';
import { getAccessToken } from '@/services/auth';

import { ThemedText } from './themed-text';
import { ThemedView } from './themed-view';

const API_BASE_URL = process.env.EXPO_PUBLIC_API_URL ?? 'http://localhost:8080';

type NavAccess = 'checking' | 'member' | 'admin' | null;

export default function AppTabs() {
  return (
      <Tabs>
        <TabSlot style={styles.tabSlot} />
        <TabList style={{display: 'none'}}>
          <TabTrigger name="explore" href="/explore" />
          <TabTrigger name="index" href="/" />
          <TabTrigger name="ratings" href="/ratings" />
          <TabTrigger name="login" href="/login" />
        </TabList>
        <CustomTabList />
      </Tabs>
  );
}

export function TabButton({ children, isFocused, ref: _ref, ...props }: TabTriggerSlotProps) {
  return (
      <Pressable {...props} style={({ pressed }) => pressed && styles.pressed}>
        <ThemedView
            type={isFocused ? 'backgroundSelected' : 'backgroundElement'}
            style={styles.tabButtonView}>
          <ThemedText type="small" themeColor={isFocused ? 'text' : 'textSecondary'}>
            {children}
          </ThemedText>
        </ThemedView>
      </Pressable>
  );
}

export function CustomTabList() {
  const pathname = usePathname();
  const [access, setAccess] = useState<NavAccess>(null);
  const previousToken = useRef<string | null>(null);

  useEffect(() => {
    const token = getAccessToken();

    if (token !== previousToken.current) {
      previousToken.current = token;
      setAccess(token ? 'checking' : null);
    }

    if (!token) {
      return;
    }

    const controller = new AbortController();

    async function checkNavAccess() {
      try {
        const response = await fetch(`${API_BASE_URL}/api/me`, {
          headers: { Authorization: `Bearer ${token}` },
          credentials: 'omit',
          redirect: 'error',
          cache: 'no-store',
          signal: controller.signal,
        });

        const profile = response.ok ? await response.json() : null;

        if (controller.signal.aborted || getAccessToken() !== token) {
          return;
        }

        if (profile?.authenticated !== true) {
          setAccess(null);
          return;
        }

        setAccess(profile.isAdmin === true ? 'admin' : 'member');
      } catch {
        if (!controller.signal.aborted && getAccessToken() === token) {
          setAccess(null);
        }
      }
    }

    void checkNavAccess();
    return () => controller.abort();
  }, [pathname]);

  return (
      <View style={styles.tabListContainer}>
        <ThemedView type="backgroundElement" style={styles.innerContainer}>
          <ThemedText type="smallBold" style={styles.brandText}>
            Expo Starter
          </ThemedText>

          {access === 'admin' && (
              <Pressable
                  accessibilityRole="button"
                  accessibilityLabel="Manage admins"
                  onPress={() => router.push('/admin')}
                  style={({ pressed }) => pressed && styles.pressed}>
                <ThemedView type="backgroundSelected" style={styles.duckButton}>
                  <ThemedText>🦆</ThemedText>
                </ThemedView>
              </Pressable>
          )}

          <TabTrigger name="explore" asChild>
            <TabButton>Explore</TabButton>
          </TabTrigger>
          <TabTrigger name="index" asChild>
            <TabButton>Home</TabButton>
          </TabTrigger>
          <TabTrigger name="ratings" asChild>
            <TabButton>Ratings</TabButton>
          </TabTrigger>

          {access === null && (
            <TabTrigger name="login" asChild>
              <TabButton>Login</TabButton>
            </TabTrigger>
          )}

          {access !== null && (
              <Pressable
                  accessibilityRole="button"
                  onPress={() => router.push('/settings')}
                  style={({ pressed }) => pressed && styles.pressed}>
                <ThemedView type="backgroundElement" style={styles.tabButtonView}>
                  <ThemedText type="small" themeColor="textSecondary">
                    Settings
                  </ThemedText>
                </ThemedView>
              </Pressable>
          )}

        </ThemedView>
      </View>
  );
}

const styles = StyleSheet.create({
  tabSlot: {
    flex: 1,
    paddingTop: 104,
  },
  tabListContainer: {
    position: 'absolute',
    top: 0,
    width: '100%',
    padding: Spacing.three,
    justifyContent: 'center',
    alignItems: 'center',
    flexDirection: 'row',
  },
  innerContainer: {
    paddingVertical: Spacing.two,
    paddingHorizontal: Spacing.five,
    borderRadius: Spacing.five,
    flexDirection: 'row',
    alignItems: 'center',
    flexGrow: 1,
    gap: Spacing.two,
    maxWidth: MaxContentWidth,
  },
  brandText: {
    marginRight: 'auto',
  },
  pressed: {
    opacity: 0.7,
  },
  tabButtonView: {
    paddingVertical: Spacing.one,
    paddingHorizontal: Spacing.three,
    borderRadius: Spacing.three,
  },
  duckButton: {
    minWidth: 44,
    minHeight: 44,
    alignItems: 'center',
    justifyContent: 'center',
    borderRadius: Spacing.three,
  },
});
