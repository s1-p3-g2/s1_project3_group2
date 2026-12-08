import {
    GoogleSignin,
    isSuccessResponse,
} from '@react-native-google-signin/google-signin';

const GOOGLE_WEB_CLIENT_ID =
    process.env.EXPO_PUBLIC_GOOGLE_CLIENT_ID || '';

GoogleSignin.configure({
    // This must be the Web OAuth client ID so Google includes an ID token.
    webClientId: GOOGLE_WEB_CLIENT_ID,
});

export async function signInWithGoogleIdToken(): Promise<string> {
    await GoogleSignin.hasPlayServices({
        showPlayServicesUpdateDialog: true,
    });

    const response = await GoogleSignin.signIn();

    if (!isSuccessResponse(response) || !response.data.idToken) {
        throw new Error('Google sign-in was cancelled or returned no ID token.');
    }

    return response.data.idToken;
}

export async function signOutGoogle(): Promise<void> {
    await GoogleSignin.signOut();
}
