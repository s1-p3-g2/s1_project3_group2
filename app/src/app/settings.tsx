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
const MAX_PROFILE_PIC_URL_LENGTH = 500;

type SettingsState =
    | { status: 'loading' }
    | { status: 'error'; message: string }
    | {
    status: 'ready';
    username: string | null;
    bio: string | null;
    profilePic: string | null;
};

function isSafeHttpsUrl(value: string): boolean {
    try {
        const url = new URL(value);

        return (
            url.protocol === 'https:' &&
            Boolean(url.hostname) &&
            !url.username &&
            !url.password
        );
    } catch {
        return false;
    }
}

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
        bio: typeof profile.bio === 'string' ? profile.bio : null,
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
    const [draftBio, setDraftBio] = useState('');
    const [draftProfilePic, setDraftProfilePic] = useState('');
    const [photoPreviewError, setPhotoPreviewError] = useState(false);
    const [saveMessage, setSaveMessage] = useState<string | null>(null);
    const [saving, setSaving] = useState(false);
    const [signingOut, setSigningOut] = useState(false);

    useFocusEffect(
        useCallback(() => {
            const controller = new AbortController();
            const token = getAccessToken();

            setState({ status: 'loading' });
            setSaveMessage(null);
            setPhotoPreviewError(false);

            loadSettings(controller.signal)
                .then((settings) => {
                    if (
                        !controller.signal.aborted &&
                        getAccessToken() === token
                    ) {
                        setState(settings);

                        if (settings.status === 'ready') {
                            setDraftUsername(settings.username ?? '');
                            setDraftBio(settings.bio ?? '');
                            setDraftProfilePic(settings.profilePic ?? '');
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

    async function saveProfile() {
        const username = draftUsername.trim();
        const bio = draftBio.trim();
        const profilePic = draftProfilePic.trim();

        if (!username) {
            setSaveMessage('Display name cannot be blank.');
            return;
        }

        if (username.length > 100) {
            setSaveMessage(
                'Display name cannot exceed 100 characters.'
            );
            return;
        }

        if (bio.length > 250) {
            setSaveMessage('Bio cannot exceed 250 characters.');
            return;
        }

        if (profilePic.length > MAX_PROFILE_PIC_URL_LENGTH) {
            setSaveMessage(
                'Profile photo URL cannot exceed 500 characters.'
            );
            return;
        }

        if (profilePic && !isSafeHttpsUrl(profilePic)) {
            setSaveMessage(
                'Profile photo URL must be a valid HTTPS URL.'
            );
            return;
        }

        if (profilePic && photoPreviewError) {
            setSaveMessage(
                'Invalid image link. Please use a direct image URL.'
            );
            return;
        }

        const token = getAccessToken();

        if (!token) {
            setSaveMessage('Sign in again before saving your profile.');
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
                    username,
                    bio: bio || null,
                    profilePic: profilePic || null,
                }),
            });

            if (response.status === 401) {
                setSaveMessage(
                    'Sign in again before saving your profile.'
                );
                return;
            }

            if (response.status === 400) {
                setSaveMessage('Please check your profile information.');
                return;
            }

            if (!response.ok) {
                setSaveMessage('Could not save your profile.');
                return;
            }

            setDraftUsername(username);
            setDraftBio(bio);
            setDraftProfilePic(profilePic);
            setPhotoPreviewError(false);

            setState({
                status: 'ready',
                username,
                bio: bio || null,
                profilePic: profilePic || null,
            });

            setSaveMessage('Profile saved.');
        } catch {
            setSaveMessage('Could not save your profile.');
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
    const previewUrl = draftProfilePic.trim();
    const canPreviewPhoto =
        previewUrl.length > 0 && isSafeHttpsUrl(previewUrl);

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
                    <>
                        <View style={styles.profileRow}>
                            <View style={styles.photoColumn}>
                                {canPreviewPhoto && !photoPreviewError ? (
                                    <Image
                                        accessibilityLabel="Profile photo preview"
                                        onError={() =>
                                            setPhotoPreviewError(true)
                                        }
                                        source={{ uri: previewUrl }}
                                        style={styles.profilePhoto}
                                    />
                                ) : (
                                    <View
                                        accessible
                                        accessibilityLabel={
                                            previewUrl
                                                ? 'Invalid image link'
                                                : 'No profile photo'
                                        }
                                        style={styles.profilePlaceholder}
                                    >
                                        <Text style={styles.placeholderText}>
                                            {previewUrl
                                                ? 'Invalid image link'
                                                : 'No photo'}
                                        </Text>
                                    </View>
                                )}

                                <Text style={styles.label}>
                                    Profile photo URL
                                </Text>

                                <TextInput
                                    accessibilityLabel="Profile photo URL"
                                    editable={!controlsDisabled}
                                    keyboardType="url"
                                    onChangeText={(value) => {
                                        setDraftProfilePic(value);
                                        setPhotoPreviewError(false);
                                        setSaveMessage(null);
                                    }}
                                    placeholder="https://example.com/photo.png"
                                    placeholderTextColor={
                                        colors.textSecondary
                                    }
                                    style={styles.input}
                                    value={draftProfilePic}
                                />
                            </View>

                            <View style={styles.formColumn}>
                                <Text style={styles.label}>
                                    Display name
                                </Text>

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

                                <Text style={styles.label}>Bio</Text>

                                <TextInput
                                    accessibilityLabel="Bio"
                                    editable={!controlsDisabled}
                                    maxLength={250}
                                    multiline
                                    numberOfLines={6}
                                    onChangeText={(value) => {
                                        setDraftBio(value);
                                        setSaveMessage(null);
                                    }}
                                    placeholder="Tell people about yourself"
                                    placeholderTextColor={
                                        colors.textSecondary
                                    }
                                    style={[
                                        styles.input,
                                        styles.bioInput,
                                    ]}
                                    textAlignVertical="top"
                                    value={draftBio}
                                />

                                <Pressable
                                    accessibilityRole="button"
                                    disabled={controlsDisabled}
                                    onPress={() => void saveProfile()}
                                    style={({ pressed }) => [
                                        styles.button,
                                        pressed && styles.pressed,
                                    ]}
                                >
                                    <Text style={styles.label}>
                                        {saving
                                            ? 'Saving…'
                                            : 'Save profile'}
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

                        <View style={styles.footer}>
                            <Pressable
                                accessibilityRole="button"
                                disabled={controlsDisabled}
                                onPress={() => void signOut()}
                                style={({ pressed }) => [
                                    styles.button,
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
                    </>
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
        maxWidth: 800,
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
        width: 220,
        gap: 12,
    },
    formColumn: {
        flex: 1,
        gap: 12,
    },
    profilePhoto: {
        width: 180,
        height: 180,
        alignSelf: 'center',
        borderRadius: 90,
        backgroundColor: colors.backgroundElement,
    },
    profilePlaceholder: {
        width: 180,
        height: 180,
        alignSelf: 'center',
        alignItems: 'center',
        justifyContent: 'center',
        borderRadius: 90,
        backgroundColor: colors.backgroundElement,
        borderWidth: 1,
        borderColor: colors.border,
    },
    placeholderText: {
        color: colors.textSecondary,
        fontSize: 14,
        textAlign: 'center',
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
    bioInput: {
        minHeight: 140,
        paddingTop: 12,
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
    footer: {
        alignItems: 'flex-end',
    },
    pressed: {
        opacity: 0.75,
    },
});