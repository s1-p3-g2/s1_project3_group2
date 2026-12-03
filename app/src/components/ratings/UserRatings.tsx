import {ActivityIndicator, Button, FlatList, StyleSheet} from 'react-native';
import {TextInput, useNativeState} from '@expo/ui';
import {useState} from 'react';
import {
  deleteMyRating,
  getMyRating,
  getMyRatings,
  postMyRating,
  putMyRating,
  RatingResponse,
} from '@/services/ratings-api';
import {RadioGroup} from '@/components/CustomRadioSelect';
import {ThemedText} from '@/components/themed-text';
import {ThemedView} from '@/components/themed-view';

type RatingChoice = 'true' | 'false';

export default function UserRatingsModule() {
  const duckId = useNativeState('');
  const [isPositive, setIsPositive] = useState(true);
  const [ratings, setRatings] = useState<RatingResponse[]>([]);
  const [rating, setRating] = useState<RatingResponse>();
  const [loading, setLoading] = useState(false);
  const [message, setMessage] = useState<string>();
  const [error, setError] = useState<string>();

  function parseDuckId() {
    const value = Number.parseInt(duckId.get(), 10);
    if (!Number.isInteger(value) || value <= 0) {
      throw new Error('Duck Id must be a positive number.');
    }
    return value;
  }

  async function run(action: () => Promise<void>) {
    try {
      setLoading(true);
      setError(undefined);
      setMessage(undefined);
      await action();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unknown error');
    } finally {
      setLoading(false);
    }
  }

  return (
    <ThemedView style={styles.container}>
      <ThemedText type="subtitle">My Ratings</ThemedText>
      <ThemedText>These actions use the authenticated user API.</ThemedText>

      <Button title="Load My Ratings" disabled={loading} onPress={() => run(async () => {
        setRatings(await getMyRatings());
      })} />

      <ThemedText>Duck Id</ThemedText>
      <TextInput placeholder="eg. 2" value={duckId} />
      <RadioGroup<RatingChoice>
        options={[{label: 'Positive', value: 'true'}, {label: 'Negative', value: 'false'}]}
        selectedValue={isPositive ? 'true' : 'false'}
        onSelect={(value) => setIsPositive(value === 'true')}
      />

      <ThemedView style={styles.actions}>
        <Button title="Get My Rating" disabled={loading} onPress={() => run(async () => {
          setRating(await getMyRating(parseDuckId()));
        })} />
        <Button title="Create My Rating" disabled={loading} onPress={() => run(async () => {
          setRating(await postMyRating(parseDuckId(), isPositive));
        })} />
        <Button title="Update My Rating" disabled={loading} onPress={() => run(async () => {
          setRating(await putMyRating(parseDuckId(), isPositive));
        })} />
        <Button title="Delete My Rating" disabled={loading} onPress={() => run(async () => {
          await deleteMyRating(parseDuckId());
          setRating(undefined);
          setMessage('Rating deleted.');
        })} />
      </ThemedView>

      {loading && <ActivityIndicator />}
      {error && <ThemedText themeColor="textSecondary">Error: {error}</ThemedText>}
      {message && <ThemedText>{message}</ThemedText>}
      {rating && <RatingRow item={rating} />}
      {ratings.length > 0 && (
        <FlatList data={ratings} renderItem={({item}) => <RatingRow item={item} />}
          keyExtractor={(item) => `${item.userId}-${item.duckId}`} />
      )}
    </ThemedView>
  );
}

function RatingRow({item}: {item: RatingResponse}) {
  return <ThemedText>duck_id: {item.duckId}, isPositive: {item.isPositive ? 'true' : 'false'}</ThemedText>;
}

const styles = StyleSheet.create({
  container: {width: '100%', gap: 12},
  actions: {gap: 8},
});
