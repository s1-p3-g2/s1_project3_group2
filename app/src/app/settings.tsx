import { router, useFocusEffect } from 'expo-router';
import { useCallback, useState } from 'react';
import { Pressable, StyleSheet, Text, View } from 'react-native';

import { Colors } from '@/constants/theme';
import { getAccessToken, setAccessToken } from '@/services/auth';

const colors = Colors.light;
const BACKEND_URL =
    process.env.EXPO_PUBLIC_API_URL || 'http://localhost:8080';

type SettingsState =
    | { status: 'loading' }
    | { status: 'error'; message: string }
    | { status: 'ready'; username: string | null };

async function loadSettings(signal: AbortSignal): Promise<SettingsState> {
    const token = getAccessToken();
    if (!token) {
        return { status: 'error', message: 'Sign in to view your settings.' };
    }

    const response = await fetch(`${BACKEND_URL}/api/me`, {
        headers: { Authorization: `Bearer ${token}` },
        credentials: 'omit',
        redirect: 'error',
        cache: 'no-store',
        signal,
    });

    if (response.status === 401) {
        return { status: 'error', message: 'Sign in again to view your settings.' };
    }
    if (!response.ok) {
        throw new Error('Could not load settings.');
    }

    const profile = await response.json();
    if (profile.authenticated !== true) {
        throw new Error('Could not verify your account.');
    }

    return {
        status: 'ready',
        username: typeof profile.username === 'string' ? profile.username : null,
    };
}

export default function SettingsScreen() {
    const [state, setState] = useState<SettingsState>({ status: 'loading' });
    const [signingOut, setSigningOut] = useState(false);

    useFocusEffect(
        useCallback(() => {
            const controller = new AbortController();
            const token = getAccessToken();

            setState({ status: 'loading' });

            loadSettings(controller.signal)
                .then((settings) => {
                    if (
                        !controller.signal.aborted &&
                        getAccessToken() === token
                    ) {
                        setState(settings);
                    }
                })
                .catch(() => {
                    if (
                        !controller.signal.aborted &&
                        getAccessToken() === token
                    ) {
                        setState({
                            status: 'error',
                            message: 'Could not load settings.',
                        });
                    }
                });

            return () => controller.abort();
        }, [])
    );

    async function signOut() {
        if (signingOut) {
            return;
        }

        setSigningOut(true);

        try {
            await setAccessToken(null);
            router.replace('/login');
        } catch {
            setState({
                status: 'error',
                message:
                    'Could not remove your saved sign-in. Try signing out again.',
            });
        } finally {
            setSigningOut(false);
        }
    }

    return (
        <View style={styles.screen}>
            <View style={styles.content}>
                <View style={styles.header}>
                    <Text style={styles.title} accessibilityRole="header">
                        Settings
                    </Text>

                    <Pressable
                        accessibilityRole="button"
                        disabled={signingOut}
                        onPress={() => {
                            if (router.canGoBack()) {
                                router.back();
                            } else {
                                router.replace('/');
                            }
                        }}
                        style={({ pressed }) => [
                            styles.button,
                            pressed && styles.pressed,
                        ]}
                    >
                        <Text style={styles.label}>Back</Text>
                    </Pressable>
                </View>

                {state.status === 'loading' && (
                    <Text style={styles.text}>Loading settings…</Text>
                )}

                {state.status === 'error' && (
                    <Text style={styles.text} accessibilityRole="alert">
                        {state.message}
                    </Text>
                )}

                {state.status === 'ready' && (
                    <View style={styles.profile}>
                        <Text style={styles.label}>Display name</Text>
                        <Text style={styles.text}>
                            {state.username ?? 'Unavailable'}
                        </Text>
                    </View>
                )}

                <Pressable
                    accessibilityRole="button"
                    disabled={signingOut}
                    onPress={() => void signOut()}
                    style={({ pressed }) => [
                        styles.button,
                        pressed && styles.pressed,
                    ]}
                >
                    <Text style={styles.label}>
                        {signingOut ? 'Signing out…' : 'Sign out'}
                    </Text>
                </Pressable>
            </View>
        </View>
    );
}

const styles = StyleSheet.create({
    screen: {
        flex: 1,
        backgroundColor: colors.background,
    },
    content: {
        width: '100%',
        maxWidth: 600,
        alignSelf: 'center',
        padding: 24,
        gap: 16,
    },
    header: {
        flexDirection: 'row',
        justifyContent: 'space-between',
        alignItems: 'center',
        gap: 12,
    },
    title: {
        color: colors.text,
        fontSize: 28,
        fontWeight: 'bold',
    },
    profile: {
        gap: 4,
    },
    label: {
        color: colors.text,
        fontSize: 16,
        fontWeight: '600',
    },
    text: {
        color: colors.textSecondary,
        fontSize: 16,
    },
    button: {
        alignSelf: 'flex-start',
        minHeight: 44,
        justifyContent: 'center',
        paddingHorizontal: 16,
        borderWidth: 1,
        borderColor: colors.border,
        borderRadius: 8,
        backgroundColor: colors.backgroundElement,
    },
    pressed: {
        opacity: 0.75,
    },
});