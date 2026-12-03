import {ActivityIndicator, Button, StyleSheet} from 'react-native';
import {TextInput, useNativeState} from '@expo/ui';
import {useState} from 'react';
import {deleteRating} from '@/services/ratings-api';
import {RatingsText as ThemedText, RatingsView as ThemedView, ratingsStyles} from './ratings-theme';

export default function DeleteRatingModule() {
  const userId = useNativeState('');
  const duckId = useNativeState('');
  const [loading, setLoading] = useState(false);
  const [message, setMessage] = useState<string>();
  const [error, setError] = useState<string>();

  async function removeRating() {
    const parsedUserId = Number.parseInt(userId.get(), 10);
    const parsedDuckId = Number.parseInt(duckId.get(), 10);
    if (!Number.isInteger(parsedUserId) || parsedUserId <= 0 || !Number.isInteger(parsedDuckId) || parsedDuckId <= 0) {
      setError('User Id and Duck Id must be positive numbers.');
      return;
    }
    try {
      setLoading(true);
      setError(undefined);
      await deleteRating(parsedUserId, parsedDuckId);
      setMessage('Rating deleted.');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unknown error');
    } finally {
      setLoading(false);
    }
  }

  return (
    <ThemedView style={styles.container}>
      <ThemedText type="subtitle">Delete Any Rating</ThemedText>
      <ThemedText>User Id</ThemedText>
      <TextInput style={ratingsStyles.input} placeholder="eg. 1" value={userId} />
      <ThemedText>Duck Id</ThemedText>
      <TextInput style={ratingsStyles.input} placeholder="eg. 2" value={duckId} />
      <Button title="Delete Rating" disabled={loading} onPress={removeRating} />
      {loading && <ActivityIndicator />}
      {error && <ThemedText themeColor="textSecondary">Error: {error}</ThemedText>}
      {message && (
        <ThemedView style={ratingsStyles.response}>
          <ThemedText style={ratingsStyles.responseLabel}>Delete response</ThemedText>
          <ThemedText style={ratingsStyles.positive}>{message}</ThemedText>
        </ThemedView>
      )}
    </ThemedView>
  );
}

const styles = StyleSheet.create({container: {width: '100%', gap: 12}});
