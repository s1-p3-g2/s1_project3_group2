import { router, useFocusEffect } from 'expo-router';
import { useCallback, useState } from 'react';
import { Pressable, StyleSheet, Text, View } from 'react-native';

import { Colors } from '@/constants/theme';
import { API_URL } from '@/services/service-constants';
import { getAccessToken } from '@/services/auth';

const colors = Colors.light;
const BACKEND_URL = API_URL;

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

    useFocusEffect(
        useCallback(() => {
            const controller = new AbortController();
            setState({ status: 'loading' });

            loadSettings(controller.signal)
                .then((settings) => {
                    if (!controller.signal.aborted) {
                        setState(settings);
                    }
                })
                .catch(() => {
                    if (!controller.signal.aborted) {
                        setState({ status: 'error', message: 'Could not load settings.' });
                    }
                });

            return () => controller.abort();
        }, [])
    );

    return (
        <View style={styles.screen}>
            <View style={styles.content}>
                <View style={styles.header}>
                    <Text style={styles.title} accessibilityRole="header">
                        Settings
                    </Text>

                    <Pressable
                        accessibilityRole="button"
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
                    <Text style={styles.text} role="alert">{state.message}</Text>
                )}

                {state.status === 'ready' && (
                    <View style={styles.profile}>
                        <Text style={styles.label}>Display name</Text>
                        <Text style={styles.text}>{state.username ?? 'Unavailable'}</Text>
                    </View>
                )}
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
