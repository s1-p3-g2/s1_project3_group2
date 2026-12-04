import { router, usePathname } from 'expo-router';
import { useEffect, useRef, useState } from 'react';
import {
  Tabs,
  TabList,
  TabTrigger,
  TabSlot,
  TabTriggerSlotProps,
  TabListProps,
} from 'expo-router/ui';
import { SymbolView } from 'expo-symbols';
import { Pressable, useColorScheme, View, StyleSheet } from 'react-native';

import { Colors, MaxContentWidth, Spacing } from '@/constants/theme';
import { getAccessToken } from '@/services/auth';

import { ExternalLink } from './external-link';
import { ThemedText } from './themed-text';
import { ThemedView } from './themed-view';

const API_BASE_URL = process.env.EXPO_PUBLIC_API_URL ?? 'http://localhost:8080';

type NavAccess = 'member' | 'admin' | null;

export default function AppTabs() {
  return (
      <Tabs>
        <TabSlot style={styles.tabSlot} />
        <TabList asChild>
          <CustomTabList>
            <TabTrigger name="explore" href="/explore" asChild>
              <TabButton>Explore</TabButton>
            </TabTrigger>
            <TabTrigger name="index" href={'/' as any} asChild>
              <TabButton>Home</TabButton>
            </TabTrigger>
            <TabTrigger name="ratings" href="/ratings" asChild>
              <TabButton>Ratings</TabButton>
            </TabTrigger>
            <TabTrigger name="login" href="/login" asChild>
              <TabButton>Login</TabButton>
            </TabTrigger>
          </CustomTabList>
        </TabList>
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

export function CustomTabList(props: TabListProps) {
  const scheme = useColorScheme();
  const colors = Colors[scheme === 'dark' ? 'dark' : 'light'];
  const pathname = usePathname();
  const [access, setAccess] = useState<NavAccess>(null);
  const previousToken = useRef<string | null>(null);

  useEffect(() => {
    const token = getAccessToken();

    if (token !== previousToken.current) {
      previousToken.current = token;
      setAccess(null);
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
      <View {...props} style={styles.tabListContainer}>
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

          {props.children}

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

          <ExternalLink href="https://docs.expo.dev" asChild>
            <Pressable style={styles.externalPressable}>
              <ThemedText type="link">Docs</ThemedText>
              <SymbolView
                  tintColor={colors.text}
                  name={{ ios: 'arrow.up.right.square', web: 'link' }}
                  size={12}
              />
            </Pressable>
          </ExternalLink>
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
  externalPressable: {
    flexDirection: 'row',
    justifyContent: 'center',
    alignItems: 'center',
    gap: Spacing.one,
    marginLeft: Spacing.three,
  },
});