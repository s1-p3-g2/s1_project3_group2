/**
 * @author Victoria Ha
 * @version 0.1.1
 * Description: Login screen with GitHub and Google sign-in buttons.
 * @since 12/3/2026
 */

import { useEffect, useState } from 'react';
import { Linking, Platform, Pressable, StyleSheet, Text, View } from 'react-native';
import { router } from 'expo-router';
import { Colors } from '@/constants/theme';
import { getAccessToken, setAccessToken } from '@/services/auth';
import { API_URL } from '@/services/service-constants';

const colors = Colors.light;
const BACKEND_URL = API_URL;

let pendingLogin: Promise<string> | null = null;

async function loginWith(provider: 'github' | 'google') {
    const url = `${BACKEND_URL}/oauth2/authorization/${provider}`;

    try {
        if (Platform.OS === 'web') {
            window.location.assign(url);
            return;
        }

        await Linking.openURL(url);
    } catch (error) {
        console.error('Could not open the login link:', error);
    }
}

async function getSignedInEmail(token: string): Promise<string> {
    const response = await fetch(`${BACKEND_URL}/api/me`, {
        headers: { Authorization: `Bearer ${token}` },
        credentials: 'omit',
        redirect: 'error',
    });

    if (!response.ok) {
        throw new Error('Could not verify your account. Please sign in again.');
    }

    const profile = await response.json();
    if (profile.authenticated !== true || typeof profile.email !== 'string') {
        throw new Error('The backend did not return a signed-in account.');
    }

    return profile.email;
}

async function collectAndVerifyToken(): Promise<string> {
    const response = await fetch(`${BACKEND_URL}/api/auth/token`, {
        method: 'POST',
        credentials: 'include',
        redirect: 'error',
    });

    if (!response.ok) {
        throw new Error('Could not collect your login token. Please sign in again.');
    }

    const body = await response.json();
    if (typeof body.access_token !== 'string' || !body.access_token) {
        throw new Error('The backend did not return a login token.');
    }

    const email = await getSignedInEmail(body.access_token);
    await setAccessToken(body.access_token);
    return email;
}

export default function LoginScreen() {
    const [checkingLogin, setCheckingLogin] = useState(false);
    const [email, setEmail] = useState<string | null>(null);
    const [errorMessage, setErrorMessage] = useState<string | null>(null);

    useEffect(() => {
        if (Platform.OS !== 'web' || typeof window === 'undefined') {
            return;
        }

        const url = new URL(window.location.href);
        if (url.searchParams.get('oauth') === 'success') {
            // Consume the callback marker once, including during React development remounts.
            url.searchParams.delete('oauth');
            window.history.replaceState(window.history.state, '', url.toString());

            if (!pendingLogin) {
                setAccessToken(null);
                pendingLogin = collectAndVerifyToken().finally(() => {
                    pendingLogin = null;
                });
            }
        }

        const token = getAccessToken();
        const login = pendingLogin ?? (token ? getSignedInEmail(token) : null);
        if (!login) {
            return;
        }

        let active = true;
        setCheckingLogin(true);

        login.then(
            (verifiedEmail) => {
                if (active) {
                    setEmail(verifiedEmail);
                    setErrorMessage(null);
                    setCheckingLogin(false);
                    router.replace('/');
                }
            },
            (error: unknown) => {
                if (active) {
                    setAccessToken(null);
                    setEmail(null);
                    setErrorMessage(
                        error instanceof Error ? error.message : 'Please sign in again.'
                    );
                    setCheckingLogin(false);
                }
            }
        );

        return () => {
            active = false;
        };
    }, []);

    return (
        <View style={styles.container}>
            <View style={styles.heading}>
                <Text style={styles.duck}>🦆</Text>
                <Text style={styles.title}>Rate My Duck</Text>
                <Text style={styles.description}>
                    A community-affirmed leaderboard of rubber ducks.
                </Text>

                {checkingLogin && <Text style={styles.description}>Finishing sign-in…</Text>}
                {email && <Text style={styles.description}>Signed in as {email}</Text>}
                {errorMessage && <Text style={styles.description}>{errorMessage}</Text>}
            </View>

            {/* AN: Pressable handles clicks and taps; accessibilityRole labels it as a button. */}
            {!checkingLogin && !email && (
                <View style={styles.buttons}>
                    <Pressable
                        accessibilityRole="button"
                        onPress={() => loginWith('github')}
                        style={({ pressed }) => [
                            styles.button,
                            styles.githubButton,
                            pressed && styles.pressed,
                        ]}
                    >
                        <Text style={styles.githubText}>Login with GitHub</Text>
                    </Pressable>

                    <Pressable
                        accessibilityRole="button"
                        onPress={() => loginWith('google')}
                        style={({ pressed }) => [
                            styles.button,
                            styles.googleButton,
                            pressed && styles.pressed,
                        ]}
                    >
                        <Text style={styles.googleText}>Login with Google</Text>
                    </Pressable>
                </View>
            )}
        </View>
    );
}

//this is the stylesheet it basically has a bunch of cosmetics for the login screen.
const styles = StyleSheet.create({
    container: {
        flex: 1,
        backgroundColor: colors.background,
        alignItems: 'center',
        paddingHorizontal: 24,
        paddingTop: 48,
        paddingBottom: 32,
    },
    heading: {
        alignItems: 'center',
        width: '100%',
        maxWidth: 360,
    },
    duck: {
        fontSize: 56,
        marginBottom: 12,
    },
    title: {
        color: colors.text,
        fontSize: 32,
        fontWeight: 'bold',
        textAlign: 'center',
    },
    description: {
        color: colors.textSecondary,
        fontSize: 16,
        lineHeight: 24,
        marginTop: 12,
        maxWidth: 320,
        textAlign: 'center',
    },
    buttons: {
        width: '100%',
        maxWidth: 340,
        gap: 16,
        marginTop: 48,
    },
    button: {
        minHeight: 56,
        borderRadius: 16,
        paddingVertical: 16,
        paddingHorizontal: 24,
        alignItems: 'center',
        justifyContent: 'center',
    },
    githubButton: {
        backgroundColor: colors.githubBackground,
    },
    googleButton: {
        backgroundColor: colors.backgroundElement,
        borderWidth: 1,
        borderColor: colors.border,
    },
    githubText: {
        color: colors.githubText,
        fontSize: 16,
        fontWeight: '700',
        textAlign: 'center',
    },
    googleText: {
        color: colors.googleText,
        fontSize: 16,
        fontWeight: '600',
        textAlign: 'center',
    },
    pressed: {
        opacity: 0.75,
    },
});
