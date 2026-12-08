import {ActivityIndicator, Button, StyleSheet} from 'react-native';
import {useState} from 'react';
import {
  deleteRating,
  getRating,
  getRatingByDuck,
  getRatingByUser,
  getRatings,
  postRating,
  putRating,
  RatingResponse,
} from '@/services/ratings-api';
import {RadioGroup} from '@/components/CustomRadioSelect';
import {RatingResponseCard} from './RatingResponseCard';
import {RatingSelect} from './RatingSelect';
import {duckOptionLabel, userOptionLabel, useRatingOptions} from './rating-options';
import {RatingsText, RatingsView, ratingsColors, ratingsStyles} from './ratings-theme';

type AdminRatingOperation = 'list' | 'create' | 'update' | 'specific' | 'duck' | 'user' | 'delete';

type OperationOption = {
  label: string;
  value: number;
  operation: AdminRatingOperation;
};

const operations: OperationOption[] = [
  {label: 'View all ratings', value: 1, operation: 'list'},
  {label: 'Create a rating', value: 2, operation: 'create'},
  {label: 'Update a rating', value: 3, operation: 'update'},
  {label: 'View one rating', value: 4, operation: 'specific'},
  {label: 'View a duck’s ratings', value: 5, operation: 'duck'},
  {label: 'View a user’s ratings', value: 6, operation: 'user'},
  {label: 'Delete a rating', value: 7, operation: 'delete'},
];

export default function AdminRatingsPanel() {
  const {ducks, users, loading: optionsLoading, error: optionsError} = useRatingOptions(true);
  const [operation, setOperation] = useState<AdminRatingOperation>('list');
  const [userId, setUserId] = useState<number>();
  const [duckId, setDuckId] = useState<number>();
  const [ratingChoice, setRatingChoice] = useState(true);
  const [ratings, setRatings] = useState<RatingResponse[]>([]);
  const [rating, setRating] = useState<RatingResponse>();
  const [hasLoadedRatings, setHasLoadedRatings] = useState(false);
  const [message, setMessage] = useState<string>();
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string>();

  const selectedOperation = operations.find((item) => item.operation === operation) ?? operations[0];
  const needsUser = ['create', 'update', 'specific', 'delete', 'user'].includes(operation);
  const needsDuck = ['create', 'update', 'specific', 'delete', 'duck'].includes(operation);
  const needsChoice = operation === 'create' || operation === 'update';

  function selectOperation(value: number) {
    const next = operations.find((item) => item.value === value)?.operation;
    if (!next) return;
    setOperation(next);
    setRatings([]);
    setRating(undefined);
    setHasLoadedRatings(false);
    setMessage(undefined);
    setError(undefined);
  }

  function requireSelections() {
    if (needsUser && !userId) throw new Error('Choose a user first.');
    if (needsDuck && !duckId) throw new Error('Choose a duck first.');
  }

  async function runOperation() {
    try {
      setLoading(true);
      setError(undefined);
      setMessage(undefined);
      requireSelections();

      switch (operation) {
        case 'list':
          setRatings(await getRatings());
          setHasLoadedRatings(true);
          break;
        case 'create':
          setRating(await postRating(userId!, duckId!, ratingChoice));
          break;
        case 'update':
          setRating(await putRating(userId!, duckId!, ratingChoice));
          break;
        case 'specific':
          setRating(await getRating(duckId!, userId!));
          break;
        case 'duck':
          setRatings(await getRatingByDuck(duckId!));
          setHasLoadedRatings(true);
          break;
        case 'user':
          setRatings(await getRatingByUser(userId!));
          setHasLoadedRatings(true);
          break;
        case 'delete':
          await deleteRating(userId!, duckId!);
          setMessage('Rating deleted.');
          break;
      }
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : 'Unknown error');
    } finally {
      setLoading(false);
    }
  }

  return (
    <RatingsView style={styles.panel}>
      <RatingSelect
        label="Operation"
        placeholder="Choose an operation"
        options={operations.map(({label, value}) => ({label, value}))}
        value={selectedOperation.value}
        onChange={selectOperation}
      />

      {needsUser && (
        <RatingSelect
          label="User"
          placeholder="Choose a user"
          options={users.map((user) => ({label: userOptionLabel(user), value: user.userId}))}
          value={userId}
          onChange={setUserId}
          loading={optionsLoading}
          error={optionsError}
        />
      )}

      {needsDuck && (
        <RatingSelect
          label="Duck"
          placeholder="Choose a duck"
          options={ducks.map((duck) => ({label: duckOptionLabel(duck), value: duck.duckId}))}
          value={duckId}
          onChange={setDuckId}
          loading={optionsLoading}
        />
      )}

      {needsChoice && (
        <RadioGroup<'true' | 'false'>
          options={[{label: 'Positive', value: 'true'}, {label: 'Negative', value: 'false'}]}
          selectedValue={ratingChoice ? 'true' : 'false'}
          onSelect={(value) => setRatingChoice(value === 'true')}
        />
      )}

      <Button color={ratingsColors.primary} title={selectedOperation.label} onPress={runOperation} disabled={loading || optionsLoading} />
      {loading && <ActivityIndicator />}
      {error && <RatingsText style={ratingsStyles.error}>Error: {error}</RatingsText>}
      {message && <RatingsText style={ratingsStyles.positive}>{message}</RatingsText>}

      {hasLoadedRatings && (
        <RatingsView style={ratingsStyles.response}>
          <RatingsText style={ratingsStyles.responseLabel}>
            {operation === 'list' ? 'All ratings' : `${operation === 'duck' ? 'Duck' : 'User'} ratings`}
          </RatingsText>
          <RatingsText>{ratings.length} rating(s) found</RatingsText>
          {ratings.map((item) => (
            <RatingResponseCard key={`${item.userId}-${item.duckId}`} rating={item} title="Rating" />
          ))}
          {ratings.length === 0 && <RatingsText themeColor="textSecondary">No ratings found.</RatingsText>}
        </RatingsView>
      )}

      {rating && <RatingResponseCard rating={rating} title="Rating response" />}
    </RatingsView>
  );
}

const styles = StyleSheet.create({
  panel: {
    width: '100%',
    padding: 14,
    borderRadius: 12,
    borderWidth: 1,
    borderColor: ratingsColors.border,
    backgroundColor: ratingsColors.surface,
    gap: 12,
  },
});
