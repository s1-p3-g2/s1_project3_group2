import { router, useFocusEffect } from 'expo-router';
import { useCallback, useState } from 'react';
import { Pressable, ScrollView, StyleSheet, Text, View } from 'react-native';

import { Colors } from '@/constants/theme';
import { getAccessToken } from '@/services/auth';
import AdminRatingsPanel from '@/components/ratings/AdminRatingsPanel';
import { RatingsText, RatingsView } from '@/components/ratings/ratings-theme';

/**
 * Admin-only screen for promoting and demoting users.
 *
 * @author Victoria Ha
 * @version 0.1.1
 * @since 12/3/2026
 */
const colors = Colors.light;
const BACKEND_URL = process.env.EXPO_PUBLIC_API_URL ?? 'http://localhost:8080';

type AdminUser = {
    userId: number;
    username: string;
    isAdmin: boolean;
};

function apiOptions(token: string) {
    return {
        headers: { Authorization: `Bearer ${token}` },
        credentials: 'omit',
        redirect: 'error',
        cache: 'no-store',
    } as const;
}

async function loadAdminUsers(signal: AbortSignal): Promise<AdminUser[]> {
    const token = getAccessToken();
    if (!token) {
        throw new Error('Sign in to continue.');
    }

    const options = { ...apiOptions(token), signal };
    const meResponse = await fetch(`${BACKEND_URL}/api/me`, options);

    if (meResponse.status === 401) {
        throw new Error('Sign in again to continue.');
    }
    if (!meResponse.ok) {
        throw new Error('Could not verify your account.');
    }

    const me = await meResponse.json();
    if (me.authenticated !== true || typeof me.userId !== 'number') {
        throw new Error('Could not verify your account.');
    }
    if (me.isAdmin !== true) {
        throw new Error('Administrator access is required.');
    }

    const usersResponse = await fetch(`${BACKEND_URL}/api/users`, options);
    if (usersResponse.status === 401) {
        throw new Error('Sign in again to continue.');
    }
    if (usersResponse.status === 403) {
        throw new Error('Administrator access is required.');
    }
    if (!usersResponse.ok) {
        throw new Error('Could not load users.');
    }

    const users: AdminUser[] = await usersResponse.json();
    return users.filter((user) => user.userId !== me.userId);
}

export default function ManageAdminsScreen() {
    const [users, setUsers] = useState<AdminUser[] | null>(null);
    const [loading, setLoading] = useState(true);
    const [pendingUserId, setPendingUserId] = useState<number | null>(null);
    const [errorMessage, setErrorMessage] = useState<string | null>(null);

    useFocusEffect(
        useCallback(() => {
            const controller = new AbortController();

            setLoading(true);
            setUsers(null);
            setErrorMessage(null);

            loadAdminUsers(controller.signal)
                .then((loadedUsers) => {
                    if (!controller.signal.aborted) {
                        setUsers(loadedUsers);
                    }
                })
                .catch((error: unknown) => {
                    if (!controller.signal.aborted) {
                        setErrorMessage(
                            error instanceof Error ? error.message : 'Could not load users.'
                        );
                    }
                })
                .finally(() => {
                    if (!controller.signal.aborted) {
                        setLoading(false);
                    }
                });

            return () => controller.abort();
        }, [])
    );

    async function changeAdminStatus(user: AdminUser) {
        if (pendingUserId !== null) {
            return;
        }

        const token = getAccessToken();
        if (!token) {
            setUsers(null);
            setErrorMessage('Sign in again to continue.');
            return;
        }

        const isAdmin = !user.isAdmin;
        const options = apiOptions(token);

        setPendingUserId(user.userId);
        setErrorMessage(null);

        try {
            const response = await fetch(
                `${BACKEND_URL}/api/users/${user.userId}/admin`,
                {
                    ...options,
                    method: 'PATCH',
                    headers: {
                        ...options.headers,
                        'Content-Type': 'application/json',
                    },
                    body: JSON.stringify({ isAdmin }),
                }
            );

            if (response.status === 401 || response.status === 403) {
                setUsers(null);
                setErrorMessage(
                    response.status === 401
                        ? 'Sign in again to continue.'
                        : 'Administrator access is required.'
                );
                return;
            }

            if (response.status !== 204) {
                throw new Error('Could not update this user. Please try again.');
            }

            setUsers((currentUsers) =>
                currentUsers?.map((currentUser) =>
                    currentUser.userId === user.userId
                        ? { ...currentUser, isAdmin }
                        : currentUser
                ) ?? null
            );
        } catch {
            setErrorMessage('Could not update this user. Please try again.');
        } finally {
            setPendingUserId(null);
        }
    }

    return (
        <ScrollView style={styles.screen} contentContainerStyle={styles.content}>
            <Pressable
                accessibilityRole="button"
                onPress={() => {
                    if (router.canGoBack()) {
                        router.back();
                    } else {
                        router.replace('/leaderboard');
                    }
                }}
                style={({ pressed }) => [
                    styles.button,
                    styles.backButton,
                    pressed && styles.dimmed,
                ]}
            >
                <Text style={styles.buttonText}>Back</Text>
            </Pressable>

            {loading && <Text style={styles.text}>Checking access…</Text>}

            {errorMessage && (
                <Text style={styles.text} role="alert">
                    {errorMessage}
                </Text>
            )}

            {!loading && users !== null && (
                <>
                    <Text style={styles.title} accessibilityRole="header">
                        Manage admins
                    </Text>

                    {users.length === 0 && (
                        <Text style={styles.text}>There are no other users to manage.</Text>
                    )}

                    {users.map((user) => {
                        const action = user.isAdmin ? 'Demote' : 'Promote';

                        return (
                            <View key={user.userId} style={styles.row}>
                                <View style={styles.userDetails}>
                                    <Text style={styles.username}>{user.username}</Text>
                                    <Text style={styles.text}>
                                        {user.isAdmin ? 'Admin' : 'Member'}
                                    </Text>
                                </View>

                                <Pressable
                                    accessibilityRole="button"
                                    accessibilityLabel={`${action} ${user.username}`}
                                    disabled={pendingUserId !== null}
                                    onPress={() => void changeAdminStatus(user)}
                                    style={({ pressed }) => [
                                        styles.button,
                                        (pressed || pendingUserId !== null) && styles.dimmed,
                                    ]}
                                >
                                    <Text style={styles.buttonText}>
                                        {pendingUserId === user.userId ? 'Saving…' : action}
                                    </Text>
                                </Pressable>
                            </View>
                        );
                    })}

                    <RatingsView style={styles.ratingsSection}>
                        <RatingsText type="title">Rating administration</RatingsText>
                        <RatingsText themeColor="textSecondary">
                            Manage ratings across users and ducks.
                        </RatingsText>
                        <AdminRatingsPanel />
                    </RatingsView>
                </>
            )}
        </ScrollView>
    );
}

const styles = StyleSheet.create({
    screen: {
        flex: 1,
        backgroundColor: colors.background,
    },
    content: {
        width: '100%',
        maxWidth: 960,
        alignSelf: 'center',
        padding: 24,
        gap: 12,
    },
    title: {
        color: colors.text,
        fontSize: 28,
        fontWeight: 'bold',
    },
    text: {
        color: colors.textSecondary,
        fontSize: 16,
    },
    row: {
        flexDirection: 'row',
        alignItems: 'center',
        gap: 12,
        padding: 12,
        borderWidth: 1,
        borderColor: colors.border,
        borderRadius: 12,
        backgroundColor: colors.backgroundElement,
    },
    userDetails: {
        flex: 1,
    },
    username: {
        color: colors.text,
        fontSize: 16,
        fontWeight: '600',
    },
    button: {
        minHeight: 44,
        minWidth: 96,
        justifyContent: 'center',
        alignItems: 'center',
        paddingHorizontal: 12,
        borderWidth: 1,
        borderColor: colors.border,
        borderRadius: 8,
    },
    backButton: {
        alignSelf: 'flex-start',
    },
    buttonText: {
        color: colors.text,
        fontWeight: '600',
    },
    dimmed: {
        opacity: 0.6,
    },
    ratingsSection: {
        width: '100%',
        padding: 14,
        borderWidth: 1,
        borderColor: colors.border,
        borderRadius: 16,
        backgroundColor: colors.backgroundElement,
        gap: 12,
    },
});
