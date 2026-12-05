/**
 * Completes the browser OAuth callback.
 *
 * @author Victoria Ha
 * @version 0.1.0
 * @since 12/4/2026
 */

import { Text, View } from 'react-native';
import * as WebBrowser from 'expo-web-browser';

WebBrowser.maybeCompleteAuthSession();

/**
 * Displays a fallback while the OAuth popup completes.
 */
export default function AuthCallbackScreen() {
    return (
        <View style={{ flex: 1, alignItems: 'center', justifyContent: 'center' }}>
            <Text>Returning to Rate My Duck…</Text>
            <Text>If this window stays open, close it and try signing in again.</Text>
        </View>
    );
}