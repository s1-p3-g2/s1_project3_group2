import {ActivityIndicator, Button, StyleSheet} from 'react-native';
import {useState} from 'react';
import {getDuckRanking, RankingResponse} from '@/services/ratings-api';
import {RatingsText as ThemedText, RatingsView as ThemedView, ratingsColors} from './ratings-theme';
import {RankingResponseCard} from './RatingResponseCard';
import {BottomTabInset, MaxContentWidth, Spacing} from '@/constants/theme';
import {RatingSelect} from './RatingSelect';
import {duckOptionLabel, useRatingOptions} from './rating-options';

export default function ViewDuckRankingModule() {
  const {ducks, loading: optionsLoading, error: optionsError} = useRatingOptions();
  const [duckId, setDuckId] = useState<number>();
  const [ranking, setRanking] = useState<RankingResponse>();
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function viewDuckRanking() {
    try {
      setLoading(true);
      setError(null);

      if (!duckId) {
        throw new Error('Select a duck before loading its ranking.');
      }

      setRanking(await getDuckRanking(duckId));
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : 'Unknown error');
    } finally {
      setLoading(false);
    }
  }

  return (
    <ThemedView style={styles.container}>
      <ThemedView style={styles.safeArea}>
        <ThemedText type="subtitle">Get Duck Ranking</ThemedText>
        <RatingSelect
          label="Duck"
          placeholder="Choose a duck"
          options={ducks.map((duck) => ({label: duckOptionLabel(duck), value: duck.duckId}))}
          value={duckId}
          onChange={setDuckId}
          loading={optionsLoading}
          error={optionsError}
        />
        <Button
          color={ratingsColors.primary}
          title="Get Ranking"
          onPress={viewDuckRanking}
          disabled={loading || optionsLoading}
        />

        {loading && <ActivityIndicator />}
        {error && <ThemedText themeColor="textSecondary">Error: {error}</ThemedText>}
        {!loading && !error && ranking && <RankingResponseCard ranking={ranking} />}
      </ThemedView>
    </ThemedView>
  );
}

const styles = StyleSheet.create({
  container: {
    flex: 1,
    justifyContent: 'center',
    alignItems: 'center',
    paddingTop: 24,
  },
  safeArea: {
    flex: 1,
    width: '100%',
    maxWidth: MaxContentWidth,
    alignSelf: 'center',
    alignItems: 'stretch',
    paddingHorizontal: Spacing.four,
    paddingBottom: BottomTabInset + Spacing.three,
    gap: Spacing.three,
  },
});
