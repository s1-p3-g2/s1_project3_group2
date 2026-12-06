import { useEffect, useState } from 'react';
import { Platform, Pressable, Text, View } from 'react-native';
import { DefaultTheme, ThemeProvider, Stack } from 'expo-router';

import { Colors } from '@/constants/theme';
import { initializeAccessToken } from '@/services/auth';
// import * as SplashScreen from 'expo-splash-screen';

//these bits are commented out because the splash screen call tells expo to keep
// the splash screen open. and with that overlay disabled, the imports now unused
// and the color schemes caused a mismatch elsewhere.
// import { AnimatedSplashOverlay } from '@/components/animated-icon';
//
// SplashScreen.preventAutoHideAsync();

const colors = Colors.light;

const duckTheme = {
    ...DefaultTheme,
    colors: {
        ...DefaultTheme.colors,
        primary: colors.primary,
        background: colors.background,
        card: colors.backgroundElement,
        text: colors.text,
        border: colors.border,
        notification: colors.accent,
    },
};

export default function RootLayout() {
    const [status, setStatus] = useState<'loading' | 'ready' | 'error'>(
        Platform.OS === 'web' ? 'ready' : 'loading'
    );
    const [attempt, setAttempt] = useState(0);

    useEffect(() => {
        let active = true;

        initializeAccessToken().then(
            () => {
                if (active) {
                    setStatus('ready');
                }
            },
            () => {
                if (active) {
                    setStatus('error');
                }
            }
        );

        return () => {
            active = false;
        };
    }, [attempt]);

    return (
        <ThemeProvider value={duckTheme}>
            {status === 'ready' ? (
                <Stack screenOptions={{ headerShown: false }} />
            ) : (
                <View
                    style={{
                        flex: 1,
                        alignItems: 'center',
                        justifyContent: 'center',
                        backgroundColor: colors.background,
                        padding: 24,
                        gap: 16,
                    }}
                >
                    <Text style={{ color: colors.text }}>
                        {status === 'loading'
                            ? 'Loading your account…'
                            : 'Could not access saved sign-in information.'}
                    </Text>

                    {status === 'error' && (
                        <Pressable
                            accessibilityRole="button"
                            onPress={() => {
                                setStatus('loading');
                                setAttempt((previous) => previous + 1);
                            }}
                            style={{ padding: 16 }}
                        >
                            <Text style={{ color: colors.primary }}>
                                Try again
                            </Text>
                        </Pressable>
                    )}
                </View>
            )}
        </ThemeProvider>
    );
}