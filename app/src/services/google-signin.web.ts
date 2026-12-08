export async function signInWithGoogleIdToken(): Promise<string> {
    throw new Error('Native Google sign-in is not available on web.');
}

export async function signOutGoogle(): Promise<void> {
    return Promise.resolve();
}
