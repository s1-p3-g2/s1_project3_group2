import { router, useFocusEffect } from 'expo-router';
import { useCallback, useState } from 'react';
import {
    Image,
    Pressable,
    StyleSheet,
    Text,
    TextInput,
    View,
} from 'react-native';

import { Colors } from '@/constants/theme';
import { getAccessToken, setAccessToken } from '@/services/auth';

const colors = Colors.light;
const BACKEND_URL =
    process.env.EXPO_PUBLIC_API_URL || 'http://localhost:8080';

type SettingsState =
    | { status: 'loading' }
    | { status: 'error'; message: string }
    | {
    status: 'ready';
    username: string | null;
    profilePic: string | null;
};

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
        return {
            status: 'error',
            message: 'Sign in again to view your settings.',
        };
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
        username:
            typeof profile.username === 'string'
                ? profile.username
                : null,
        profilePic:
            typeof profile.profilePic === 'string'
                ? profile.profilePic
                : null,
    };
}

export default function SettingsScreen() {
    const [state, setState] = useState<SettingsState>({
        status: 'loading',
    });
    const [draftUsername, setDraftUsername] = useState('');
    const [saveMessage, setSaveMessage] = useState<string | null>(null);
    const [saving, setSaving] = useState(false);
    const [signingOut, setSigningOut] = useState(false);

    useFocusEffect(
        useCallback(() => {
            const controller = new AbortController();
            const token = getAccessToken();

            setState({ status: 'loading' });
            setSaveMessage(null);

            loadSettings(controller.signal)
                .then((settings) => {
                    if (
                        !controller.signal.aborted &&
                        getAccessToken() === token
                    ) {
                        setState(settings);

                        if (settings.status === 'ready') {
                            setDraftUsername(settings.username ?? '');
                        }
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

    async function saveDisplayName() {
        const trimmedUsername = draftUsername.trim();

        if (!trimmedUsername) {
            setSaveMessage('Display name cannot be blank.');
            return;
        }

        if (trimmedUsername.length > 100) {
            setSaveMessage(
                'Display name cannot exceed 100 characters.'
            );
            return;
        }

        const token = getAccessToken();

        if (!token) {
            setSaveMessage(
                'Sign in again before saving your display name.'
            );
            return;
        }

        setSaving(true);
        setSaveMessage(null);

        try {
            const response = await fetch(`${BACKEND_URL}/api/users/me`, {
                method: 'PATCH',
                headers: {
                    Authorization: `Bearer ${token}`,
                    'Content-Type': 'application/json',
                },
                credentials: 'omit',
                redirect: 'error',
                body: JSON.stringify({
                    username: trimmedUsername,
                }),
            });

            if (response.status === 401) {
                setSaveMessage(
                    'Sign in again before saving your display name.'
                );
                return;
            }

            if (response.status === 400) {
                setSaveMessage('Please enter a valid display name.');
                return;
            }

            if (!response.ok) {
                setSaveMessage('Could not save your display name.');
                return;
            }

            setDraftUsername(trimmedUsername);

            if (state.status === 'ready') {
                setState({
                    status: 'ready',
                    username: trimmedUsername,
                    profilePic: state.profilePic,
                });
            }

            setSaveMessage('Display name saved.');
        } catch {
            setSaveMessage('Could not save your display name.');
        } finally {
            setSaving(false);
        }
    }

    async function signOut() {
        if (signingOut || saving) {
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

    const controlsDisabled = signingOut || saving;

    return (
        <View style={styles.screen}>
            <View style={styles.content}>
                <View style={styles.header}>
                    <Text style={styles.title} accessibilityRole="header">
                        Settings
                    </Text>

                    <Pressable
                        accessibilityRole="button"
                        disabled={controlsDisabled}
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
                    <View style={styles.profileRow}>
                        <View style={styles.photoColumn}>
                            {state.profilePic ? (
                                <Image
                                    accessibilityLabel="Profile photo"
                                    source={{ uri: state.profilePic }}
                                    style={styles.profilePhoto}
                                />
                            ) : (
                                <View
                                    accessible
                                    accessibilityLabel="No profile photo"
                                    style={styles.profilePlaceholder}
                                >
                                    <Text style={styles.placeholderText}>
                                        No photo
                                    </Text>
                                </View>
                            )}

                            <Pressable
                                accessibilityRole="button"
                                disabled={controlsDisabled}
                                onPress={() => void signOut()}
                                style={({ pressed }) => [
                                    styles.button,
                                    styles.signOutButton,
                                    pressed && styles.pressed,
                                ]}
                            >
                                <Text style={styles.label}>
                                    {signingOut
                                        ? 'Signing out…'
                                        : 'Sign out'}
                                </Text>
                            </Pressable>
                        </View>

                        <View style={styles.formColumn}>
                            <Text style={styles.label}>Display name</Text>

                            <TextInput
                                accessibilityLabel="Display name"
                                editable={!controlsDisabled}
                                maxLength={100}
                                onChangeText={(value) => {
                                    setDraftUsername(value);
                                    setSaveMessage(null);
                                }}
                                placeholder="Enter a display name"
                                placeholderTextColor={
                                    colors.textSecondary
                                }
                                style={styles.input}
                                value={draftUsername}
                            />

                            <Pressable
                                accessibilityRole="button"
                                disabled={controlsDisabled}
                                onPress={() => void saveDisplayName()}
                                style={({ pressed }) => [
                                    styles.button,
                                    pressed && styles.pressed,
                                ]}
                            >
                                <Text style={styles.label}>
                                    {saving
                                        ? 'Saving…'
                                        : 'Save display name'}
                                </Text>
                            </Pressable>

                            {saveMessage && (
                                <Text
                                    accessibilityRole="alert"
                                    style={styles.text}
                                >
                                    {saveMessage}
                                </Text>
                            )}
                        </View>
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
        maxWidth: 700,
        alignSelf: 'center',
        padding: 24,
        gap: 24,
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
    profileRow: {
        flexDirection: 'row',
        alignItems: 'flex-start',
        gap: 28,
    },
    photoColumn: {
        alignItems: 'center',
        gap: 16,
    },
    formColumn: {
        flex: 1,
        gap: 12,
    },
    profilePhoto: {
        width: 140,
        height: 140,
        borderRadius: 70,
        backgroundColor: colors.backgroundElement,
    },
    profilePlaceholder: {
        width: 140,
        height: 140,
        borderRadius: 70,
        alignItems: 'center',
        justifyContent: 'center',
        backgroundColor: colors.backgroundElement,
        borderWidth: 1,
        borderColor: colors.border,
    },
    placeholderText: {
        color: colors.textSecondary,
        fontSize: 14,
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
    input: {
        minHeight: 44,
        paddingHorizontal: 12,
        borderWidth: 1,
        borderColor: colors.border,
        borderRadius: 8,
        color: colors.text,
        backgroundColor: colors.backgroundElement,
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
    signOutButton: {
        alignSelf: 'center',
    },
    pressed: {
        opacity: 0.75,
    },
});