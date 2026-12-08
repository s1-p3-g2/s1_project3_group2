import {ActivityIndicator, Button, StyleSheet} from 'react-native';
import {useEffect, useState} from 'react';
import {
  deleteMyRating,
  getMyRating,
  getMyRatings,
  postMyRating,
  putMyRating,
  RatingResponse,
} from '@/services/ratings-api';
import {RadioGroup} from '@/components/CustomRadioSelect';
import {RatingResponseCard} from './RatingResponseCard';
import {RatingsText, RatingsView, ratingsColors, ratingsStyles} from './ratings-theme';
import {RatingSelect} from './RatingSelect';
import {duckOptionsFor, useRatingOptions} from './rating-options';

type RatingChoice = 'true' | 'false';

export default function UserRatingsModule() {
  const {ducks, loading: optionsLoading, error: duckOptionsError} = useRatingOptions();
  const [personalRatedDuckIds, setPersonalRatedDuckIds] = useState<number[]>([]);
  const [personalRatingsLoading, setPersonalRatingsLoading] = useState(true);
  const [personalRatingsError, setPersonalRatingsError] = useState<string>();
  const [getDuckId, setGetDuckId] = useState<number>();
  const [createDuckId, setCreateDuckId] = useState<number>();
  const [updateDuckId, setUpdateDuckId] = useState<number>();
  const [deleteDuckId, setDeleteDuckId] = useState<number>();
  const [createPositive, setCreatePositive] = useState(true);
  const [updatePositive, setUpdatePositive] = useState(true);
  const [ratings, setRatings] = useState<RatingResponse[]>([]);
  const [getResponse, setGetResponse] = useState<RatingResponse>();
  const [createResponse, setCreateResponse] = useState<RatingResponse>();
  const [updateResponse, setUpdateResponse] = useState<RatingResponse>();
  const [deleteResponse, setDeleteResponse] = useState<string>();
  const [loadingAction, setLoadingAction] = useState<string>();
  const [errors, setErrors] = useState<Record<string, string>>({});

  function updatePersonalRatedDucks(loadedRatings: RatingResponse[]) {
    setPersonalRatedDuckIds([...new Set(loadedRatings.map((rating) => rating.duckId))]);
  }

  useEffect(() => {
    let active = true;
    getMyRatings(1000)
      .then((loadedRatings) => {
        if (active) updatePersonalRatedDucks(loadedRatings);
      })
      .catch((reason) => {
        if (active) {
          setPersonalRatingsError(reason instanceof Error ? reason.message : 'Could not load your ratings.');
        }
      })
      .finally(() => {
        if (active) setPersonalRatingsLoading(false);
      });

    return () => {
      active = false;
    };
  }, []);

  function parseDuckId(value: number | undefined) {
    if (!Number.isInteger(value) || !value || value <= 0) {
      throw new Error('Choose a duck first.');
    }
    return value;
  }

  async function run(action: string, callback: () => Promise<void>) {
    try {
      setLoadingAction(action);
      setErrors((current) => ({...current, [action]: ''}));
      await callback();
    } catch (err) {
      setErrors((current) => ({
        ...current,
        [action]: err instanceof Error ? err.message : 'Unknown error',
      }));
    } finally {
      setLoadingAction(undefined);
    }
  }

  function errorFor(action: string) {
    return errors[action] ? <RatingsText style={ratingsStyles.error}>Error: {errors[action]}</RatingsText> : null;
  }

  return (
    <RatingsView>
      <RatingsText type="subtitle">My Ratings</RatingsText>
      <RatingsText themeColor="textSecondary">Manage your own ratings with the signed-in account.</RatingsText>
      <RatingsText themeColor="textSecondary">Each authenticated-user operation has its own input and response.</RatingsText>
      {(duckOptionsError || personalRatingsError) && (
        <RatingsText style={ratingsStyles.error}>
          Error loading rating options: {duckOptionsError ?? personalRatingsError}
        </RatingsText>
      )}

      <RatingsView style={styles.operationBox}>
        <RatingsText type="subtitle">List all my ratings</RatingsText>
        <RatingsText themeColor="textSecondary">Returns every rating under the signed-in account.</RatingsText>
        <Button color={ratingsColors.primary} title="Load My Ratings" disabled={Boolean(loadingAction)} onPress={() => run('list', async () => {
          const loadedRatings = await getMyRatings();
          setRatings(loadedRatings);
          updatePersonalRatedDucks(loadedRatings);
        })} />
        {loadingAction === 'list' && <ActivityIndicator />}
        {errorFor('list')}
        <RatingsView style={ratingsStyles.response}>
          <RatingsText style={ratingsStyles.responseLabel}>List response</RatingsText>
          <RatingsText style={ratingsStyles.responseValue}>{ratings.length} rating(s) found</RatingsText>
          {ratings.length === 0
            ? <RatingsText themeColor="textSecondary">No ratings returned.</RatingsText>
            : ratings.map((rating) => <RatingResponseCard key={`${rating.userId}-${rating.duckId}`} rating={rating} title="Account rating" />)}
        </RatingsView>
      </RatingsView>

      <RatingsView style={styles.operationBox}>
        <RatingsText type="subtitle">Get my rating</RatingsText>
        <RatingSelect
          label="Duck"
          placeholder="Choose a duck"
          accessibilityLabel="Get my rating duck"
          options={duckOptionsFor(ducks, personalRatedDuckIds, 'rated')}
          value={getDuckId}
          onChange={setGetDuckId}
          loading={optionsLoading || personalRatingsLoading}
        />
        <Button color={ratingsColors.primary} title="Get My Rating" disabled={Boolean(loadingAction)} onPress={() => run('get', async () => {
          setGetResponse(await getMyRating(parseDuckId(getDuckId)));
        })} />
        {loadingAction === 'get' && <ActivityIndicator />}
        {errorFor('get')}
        {getResponse && <RatingResponseCard rating={getResponse} title="Get response" />}
      </RatingsView>

      <RatingsView style={styles.operationBox}>
        <RatingsText type="subtitle">Create my rating</RatingsText>
        <RatingSelect
          label="Duck"
          placeholder="Choose a duck"
          accessibilityLabel="Create my rating duck"
          options={duckOptionsFor(ducks, personalRatedDuckIds, 'unrated')}
          value={createDuckId}
          onChange={setCreateDuckId}
          loading={optionsLoading || personalRatingsLoading}
        />
        <RadioGroup<RatingChoice>
          options={[{label: 'Positive', value: 'true'}, {label: 'Negative', value: 'false'}]}
          selectedValue={createPositive ? 'true' : 'false'}
          onSelect={(value) => setCreatePositive(value === 'true')}
        />
        <Button color={ratingsColors.primary} title="Create My Rating" disabled={Boolean(loadingAction)} onPress={() => run('create', async () => {
          const selectedDuckId = parseDuckId(createDuckId);
          setCreateResponse(await postMyRating(selectedDuckId, createPositive));
          setPersonalRatedDuckIds((current) => current.includes(selectedDuckId) ? current : [...current, selectedDuckId]);
        })} />
        {loadingAction === 'create' && <ActivityIndicator />}
        {errorFor('create')}
        {createResponse && <RatingResponseCard rating={createResponse} title="Create response" />}
      </RatingsView>

      <RatingsView style={styles.operationBox}>
        <RatingsText type="subtitle">Update my rating</RatingsText>
        <RatingSelect
          label="Duck"
          placeholder="Choose a duck"
          accessibilityLabel="Update my rating duck"
          options={duckOptionsFor(ducks, personalRatedDuckIds, 'rated')}
          value={updateDuckId}
          onChange={setUpdateDuckId}
          loading={optionsLoading || personalRatingsLoading}
        />
        <RadioGroup<RatingChoice>
          options={[{label: 'Positive', value: 'true'}, {label: 'Negative', value: 'false'}]}
          selectedValue={updatePositive ? 'true' : 'false'}
          onSelect={(value) => setUpdatePositive(value === 'true')}
        />
        <Button color={ratingsColors.primary} title="Update My Rating" disabled={Boolean(loadingAction)} onPress={() => run('update', async () => {
          const selectedDuckId = parseDuckId(updateDuckId);
          setUpdateResponse(await putMyRating(selectedDuckId, updatePositive));
          setPersonalRatedDuckIds((current) => current.includes(selectedDuckId) ? current : [...current, selectedDuckId]);
        })} />
        {loadingAction === 'update' && <ActivityIndicator />}
        {errorFor('update')}
        {updateResponse && <RatingResponseCard rating={updateResponse} title="Update response" />}
      </RatingsView>

      <RatingsView style={styles.operationBox}>
        <RatingsText type="subtitle">Delete my rating</RatingsText>
        <RatingSelect
          label="Duck"
          placeholder="Choose a duck"
          accessibilityLabel="Delete my rating duck"
          options={duckOptionsFor(ducks, personalRatedDuckIds, 'rated')}
          value={deleteDuckId}
          onChange={setDeleteDuckId}
          loading={optionsLoading || personalRatingsLoading}
        />
        <Button color={ratingsColors.primary} title="Delete My Rating" disabled={Boolean(loadingAction)} onPress={() => run('delete', async () => {
          const selectedDuckId = parseDuckId(deleteDuckId);
          await deleteMyRating(selectedDuckId);
          setPersonalRatedDuckIds((current) => current.filter((duckId) => duckId !== selectedDuckId));
          setDeleteResponse('Rating deleted successfully.');
        })} />
        {loadingAction === 'delete' && <ActivityIndicator />}
        {errorFor('delete')}
        {deleteResponse && (
          <RatingsView style={ratingsStyles.response}>
            <RatingsText style={ratingsStyles.responseLabel}>Delete response</RatingsText>
            <RatingsText style={ratingsStyles.positive}>{deleteResponse}</RatingsText>
          </RatingsView>
        )}
      </RatingsView>
    </RatingsView>
  );
}

const styles = StyleSheet.create({
  operationBox: {
    width: '100%',
    padding: 16,
    borderRadius: 12,
    borderWidth: 1,
    borderColor: ratingsColors.border,
    backgroundColor: ratingsColors.surfaceRaised,
    gap: 12,
  },
});
