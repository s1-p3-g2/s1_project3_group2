// Metro selects google-signin.native.ts for Android and google-signin.web.ts
// for the web bundle. This fallback keeps TypeScript module resolution happy.
export {
    signInWithGoogleIdToken,
    signOutGoogle,
} from './google-signin.web';
