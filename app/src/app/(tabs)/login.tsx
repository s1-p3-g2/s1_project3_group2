/**
 * Login screen using client-initiated OAuth with PKCE.
 *
 * @author Victoria Ha
 * @version 0.2.0
 * @since 12/4/2026
 */

import { useEffect, useRef, useState } from 'react';
import { Platform, Pressable, StyleSheet, Text, View } from 'react-native';
import * as AuthSession from 'expo-auth-session';
import { router } from 'expo-router';

import { Colors } from '@/constants/theme';
import { getAccessToken, setAccessToken } from '@/services/auth';
import { signInWithGoogleIdToken } from '@/services/google-signin';

const colors = Colors.light;

const BACKEND_URL =
    process.env.EXPO_PUBLIC_API_URL || 'http://localhost:8080';

const GITHUB_CLIENT_ID =
    process.env.EXPO_PUBLIC_GITHUB_CLIENT_ID || '';

const GOOGLE_CLIENT_ID =
    process.env.EXPO_PUBLIC_GOOGLE_CLIENT_ID || '';

const GITHUB_DISCOVERY = {
    authorizationEndpoint: 'https://github.com/login/oauth/authorize',
};

const GOOGLE_DISCOVERY = {
    authorizationEndpoint: 'https://accounts.google.com/o/oauth2/v2/auth',
};

type Provider = 'github' | 'google';

/**
 * Confirms that an application JWT identifies a stored account.
 */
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

/**
 * Sends the provider authorization result to the backend for token exchange.
 */
async function exchangeCode(
    provider: Provider,
    code: string,
    codeVerifier: string,
    redirectUri: string
): Promise<string> {
    const response = await fetch(`${BACKEND_URL}/auth/${provider}`, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
        },
        credentials: 'omit',
        redirect: 'error',
        body: JSON.stringify({
            code,
            codeVerifier,
            redirectUri,
        }),
    });

    if (!response.ok) {
        if (response.status === 409) {
            const otherProvider = provider === 'github' ? 'Google' : 'GitHub';

            throw new Error(
                `This email is already registered. Sign in with ${otherProvider}.`
            );
        }

        if (response.status === 403) {
            throw new Error(
                'A verified email is required. GitHub requires a verified primary email.'
            );
        }

        if (response.status === 400) {
            throw new Error(
                'The login request was rejected. Check the callback URL configuration.'
            );
        }

        throw new Error('Could not complete sign-in. Please try again.');
    }

    const body = await response.json();

    if (
        typeof body.access_token !== 'string' ||
        !body.access_token ||
        body.token_type !== 'Bearer'
    ) {
        throw new Error('The backend did not return a valid login token.');
    }

    return body.access_token;
}

async function exchangeGoogleIdToken(idToken: string): Promise<string> {
    const response = await fetch(`${BACKEND_URL}/auth/google`, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json',
        },
        credentials: 'omit',
        redirect: 'error',
        body: JSON.stringify({ idToken }),
    });

    if (!response.ok) {
        if (response.status === 403) {
            throw new Error('A verified Google email is required.');
        }

        throw new Error('Could not complete Google sign-in. Please try again.');
    }

    const body = await response.json();

    if (
        typeof body.access_token !== 'string' ||
        !body.access_token ||
        body.token_type !== 'Bearer'
    ) {
        throw new Error('The backend did not return a valid login token.');
    }

    return body.access_token;
}

/**
 * Displays provider login buttons and completes the web OAuth flow.
 */
export default function LoginScreen() {
    const [checkingLogin, setCheckingLogin] = useState(true);
    const [email, setEmail] = useState<string | null>(null);
    const [errorMessage, setErrorMessage] = useState<string | null>(null);
    const loginInProgress = useRef(false);

    const redirectUri = AuthSession.makeRedirectUri({
        path: 'auth',
    });

    const [githubRequest, , promptGithub] = AuthSession.useAuthRequest(
        {
            clientId: GITHUB_CLIENT_ID,
            redirectUri,
            responseType: AuthSession.ResponseType.Code,
            scopes: ['read:user', 'user:email'],
            usePKCE: true,
            codeChallengeMethod: AuthSession.CodeChallengeMethod.S256,
        },
        GITHUB_CLIENT_ID ? GITHUB_DISCOVERY : null
    );

    const [googleRequest, , promptGoogle] = AuthSession.useAuthRequest(
        {
            clientId: GOOGLE_CLIENT_ID,
            redirectUri,
            responseType: AuthSession.ResponseType.Code,
            scopes: ['openid', 'profile', 'email'],
            usePKCE: true,
            codeChallengeMethod: AuthSession.CodeChallengeMethod.S256,
        },
        GOOGLE_CLIENT_ID ? GOOGLE_DISCOVERY : null
    );

    useEffect(() => {
        let active = true;

        async function restoreLogin() {
            try {
                const token = await getAccessToken();

                if (!active || !token) {
                    return;
                }

                const verifiedEmail = await getSignedInEmail(token);

                if (active) {
                    setEmail(verifiedEmail);
                    router.replace('/');
                }
            } catch {
                if (active) {
                    await setAccessToken(null);
                    setEmail(null);
                    setErrorMessage('Your saved login could not be verified. Sign in again.');
                }
            } finally {
                if (active) {
                    setCheckingLogin(false);
                }
            }
        }

        void restoreLogin();

        return () => {
            active = false;
        };
    }, []);

    async function loginWith(provider: Provider) {
        if (loginInProgress.current || checkingLogin) {
            return;
        }

        if (Platform.OS !== 'web' && provider === 'google') {
            loginInProgress.current = true;
            setCheckingLogin(true);
            setErrorMessage(null);

            try {
                const googleIdToken = await signInWithGoogleIdToken();
                const token = await exchangeGoogleIdToken(googleIdToken);
                const verifiedEmail = await getSignedInEmail(token);

                await setAccessToken(token);
                setEmail(verifiedEmail);
                router.replace('/');
            } catch (error: unknown) {
                setErrorMessage(
                    error instanceof Error ? error.message : 'Please sign in again.'
                );
            } finally {
                loginInProgress.current = false;
                setCheckingLogin(false);
            }

            return;
        }

        const request = provider === 'github' ? githubRequest : googleRequest;
        const prompt = provider === 'github' ? promptGithub : promptGoogle;

        if (!request?.codeVerifier) {
            setErrorMessage('The login request is not ready. Please try again.');
            return;
        }

        loginInProgress.current = true;
        setCheckingLogin(true);
        setErrorMessage(null);

        try {
            // Open directly from the button event, before awaiting other work.
            const result = await prompt();

            if (result.type === 'cancel' || result.type === 'dismiss') {
                return;
            }

            if (result.type !== 'success') {
                throw new Error('Provider sign-in failed. Please try again.');
            }

            const code = result.params.code;

            if (!code) {
                throw new Error('The provider did not return an authorization code.');
            }

            const token = await exchangeCode(
                provider,
                code,
                request.codeVerifier,
                request.redirectUri
            );

            const verifiedEmail = await getSignedInEmail(token);

            await setAccessToken(token);
            setEmail(verifiedEmail);
            router.replace('/');
        } catch (error: unknown) {
            setErrorMessage(
                error instanceof Error ? error.message : 'Please sign in again.'
            );
        } finally {
            loginInProgress.current = false;
            setCheckingLogin(false);
        }
    }

    const githubLoginAvailable = Boolean(GITHUB_CLIENT_ID);
    const googleLoginAvailable =
        Boolean(GOOGLE_CLIENT_ID) &&
        (Platform.OS !== 'web' || Boolean(googleRequest));

    return (
        <View style={styles.container}>
            <View style={styles.heading}>
                <Text style={styles.duck}>🦆</Text>
                <Text style={styles.title}>Rate My Duck</Text>
                <Text style={styles.description}>
                    A community-affirmed leaderboard of rubber ducks.
                </Text>

                {checkingLogin && (
                    <Text style={styles.description}>Checking sign-in…</Text>
                )}

                {email && (
                    <Text style={styles.description}>Signed in as {email}</Text>
                )}

                {errorMessage && (
                    <Text style={styles.description} accessibilityRole="alert">
                        {errorMessage}
                    </Text>
                )}

                {Platform.OS === 'web' && (!GITHUB_CLIENT_ID || !GOOGLE_CLIENT_ID) && (
                    <Text style={styles.description}>
                        Configure the public OAuth client IDs to enable both providers.
                    </Text>
                )}

                {Platform.OS !== 'web' && (
                    <Text style={styles.description}>
                        Android sign-in uses the installed provider configuration and a
                        development build.
                    </Text>
                )}
            </View>

            {!email && (
                <View style={styles.buttons}>
                    <Pressable
                        accessibilityRole="button"
                        disabled={
                            checkingLogin || !githubRequest || !githubLoginAvailable
                        }
                        onPress={() => void loginWith('github')}
                        style={({ pressed }) => [
                            styles.button,
                            styles.githubButton,
                            pressed && styles.pressed,
                            (checkingLogin || !githubRequest || !githubLoginAvailable)
                            && styles.disabled,
                        ]}
                    >
                        <Text style={styles.githubText}>Login with GitHub</Text>
                    </Pressable>

                    <Pressable
                        accessibilityRole="button"
                        disabled={
                            checkingLogin || !googleRequest || !googleLoginAvailable
                        }
                        onPress={() => void loginWith('google')}
                        style={({ pressed }) => [
                            styles.button,
                            styles.googleButton,
                            pressed && styles.pressed,
                            (checkingLogin || !googleLoginAvailable)
                            && styles.disabled,
                        ]}
                    >
                        <Text style={styles.googleText}>Login with Google</Text>
                    </Pressable>
                </View>
            )}
        </View>
    );
}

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
    disabled: {
        opacity: 0.5,
    },
});
