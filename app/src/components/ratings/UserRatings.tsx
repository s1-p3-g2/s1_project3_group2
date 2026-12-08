import {ActivityIndicator, Button, StyleSheet} from 'react-native';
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
import {RatingResponseCard} from './RatingResponseCard';
import {RatingsText, RatingsView, ratingsColors, ratingsStyles} from './ratings-theme';

type RatingChoice = 'true' | 'false';

export default function UserRatingsModule() {
  const getDuckId = useNativeState('');
  const createDuckId = useNativeState('');
  const updateDuckId = useNativeState('');
  const deleteDuckId = useNativeState('');
  const [createPositive, setCreatePositive] = useState(true);
  const [updatePositive, setUpdatePositive] = useState(true);
  const [ratings, setRatings] = useState<RatingResponse[]>([]);
  const [getResponse, setGetResponse] = useState<RatingResponse>();
  const [createResponse, setCreateResponse] = useState<RatingResponse>();
  const [updateResponse, setUpdateResponse] = useState<RatingResponse>();
  const [deleteResponse, setDeleteResponse] = useState<string>();
  const [loadingAction, setLoadingAction] = useState<string>();
  const [errors, setErrors] = useState<Record<string, string>>({});

  function parseDuckId(value: string) {
    const duckId = Number.parseInt(value, 10);
    if (!Number.isInteger(duckId) || duckId <= 0) {
      throw new Error('Duck Id must be a positive number.');
    }
    return duckId;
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
      <RatingsText themeColor="textSecondary">Each authenticated-user operation has its own input and response.</RatingsText>

      <RatingsView style={styles.operationBox}>
        <RatingsText type="subtitle">List all my ratings</RatingsText>
        <RatingsText themeColor="textSecondary">Returns every rating under the signed-in account.</RatingsText>
        <Button title="Load My Ratings" disabled={Boolean(loadingAction)} onPress={() => run('list', async () => {
          setRatings(await getMyRatings());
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
        <RatingsText>Duck Id</RatingsText>
        <TextInput style={ratingsStyles.input} placeholder="eg. 2" value={getDuckId} />
        <Button title="Get My Rating" disabled={Boolean(loadingAction)} onPress={() => run('get', async () => {
          setGetResponse(await getMyRating(parseDuckId(getDuckId.get())));
        })} />
        {loadingAction === 'get' && <ActivityIndicator />}
        {errorFor('get')}
        {getResponse && <RatingResponseCard rating={getResponse} title="Get response" />}
      </RatingsView>

      <RatingsView style={styles.operationBox}>
        <RatingsText type="subtitle">Create my rating</RatingsText>
        <RatingsText>Duck Id</RatingsText>
        <TextInput style={ratingsStyles.input} placeholder="eg. 2" value={createDuckId} />
        <RadioGroup<RatingChoice>
          options={[{label: 'Positive', value: 'true'}, {label: 'Negative', value: 'false'}]}
          selectedValue={createPositive ? 'true' : 'false'}
          onSelect={(value) => setCreatePositive(value === 'true')}
        />
        <Button title="Create My Rating" disabled={Boolean(loadingAction)} onPress={() => run('create', async () => {
          setCreateResponse(await postMyRating(parseDuckId(createDuckId.get()), createPositive));
        })} />
        {loadingAction === 'create' && <ActivityIndicator />}
        {errorFor('create')}
        {createResponse && <RatingResponseCard rating={createResponse} title="Create response" />}
      </RatingsView>

      <RatingsView style={styles.operationBox}>
        <RatingsText type="subtitle">Update my rating</RatingsText>
        <RatingsText>Duck Id</RatingsText>
        <TextInput style={ratingsStyles.input} placeholder="eg. 2" value={updateDuckId} />
        <RadioGroup<RatingChoice>
          options={[{label: 'Positive', value: 'true'}, {label: 'Negative', value: 'false'}]}
          selectedValue={updatePositive ? 'true' : 'false'}
          onSelect={(value) => setUpdatePositive(value === 'true')}
        />
        <Button title="Update My Rating" disabled={Boolean(loadingAction)} onPress={() => run('update', async () => {
          setUpdateResponse(await putMyRating(parseDuckId(updateDuckId.get()), updatePositive));
        })} />
        {loadingAction === 'update' && <ActivityIndicator />}
        {errorFor('update')}
        {updateResponse && <RatingResponseCard rating={updateResponse} title="Update response" />}
      </RatingsView>

      <RatingsView style={styles.operationBox}>
        <RatingsText type="subtitle">Delete my rating</RatingsText>
        <RatingsText>Duck Id</RatingsText>
        <TextInput style={ratingsStyles.input} placeholder="eg. 2" value={deleteDuckId} />
        <Button title="Delete My Rating" disabled={Boolean(loadingAction)} onPress={() => run('delete', async () => {
          await deleteMyRating(parseDuckId(deleteDuckId.get()));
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
