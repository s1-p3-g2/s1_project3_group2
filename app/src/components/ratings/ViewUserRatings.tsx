import {ActivityIndicator, Button, FlatList, StyleSheet} from "react-native";
import {getRatingByDuck, getRatingByUser, getRatings, RatingResponse} from "@/services/ratings-api";
import {useState} from "react";
import {RatingsText as ThemedText, RatingsView as ThemedView, ratingsStyles} from "./ratings-theme";
import {RatingResponseCard} from "./RatingResponseCard";
import {BottomTabInset, MaxContentWidth, Spacing} from "@/constants/theme";
import {TextInput, useNativeState} from "@expo/ui";

export default function ViewUserRatingsModule() {
  const userId = useNativeState('');
  const [ratings, setRatings] = useState<RatingResponse[]>([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  /**
   * Effect callback function
   * Sets useStates defined above and calls api service method
   */
  async function viewUserRatings() {
    try {
      setLoading(true);
      setError(null);

      var userIdNum = parseInt(userId.get(), 10);
      if (isNaN(userIdNum) || userId.get().length == 0) {
        throw Error("User Id is not valid: Not a number or blank")
      }
      const results = await getRatingByUser(userIdNum);
      setRatings(results);
    } catch (err) {
      if (err instanceof Error) {
        setError(err.message)
      } else {
        setError("Unknown error")
      }
    } finally {
      setLoading(false)
    }
  }

  return (
      <ThemedView style={styles.container}>

        <ThemedView style={styles.safeArea}>
          <ThemedText type="subtitle">Get Duck Ratings</ThemedText>
          <Button
              title={"Get User Ratings"}
              onPress={viewUserRatings}
              disabled={loading}
            />

          <ThemedText>
            User Id
          </ThemedText>
          <TextInput
            style={ratingsStyles.input}
              placeholder="eg. 1"
              value={userId}
          />

          {loading && <ActivityIndicator />}

          {error && <ThemedText themeColor="textSecondary">Error: {error}</ThemedText>}

          {!loading && !error && (
              <ThemedText>User ratings: {ratings.length}</ThemedText>
          )}

          {!loading && !error && ratings.length > 0 && (
              <FlatList
                  data={ratings}
                  renderItem={ ({item}) =>
                      ratingRow(item)
                  }
                  keyExtractor={(rating) =>
                      `${rating.userId}-${rating.duckId}`
                  }
                  ListEmptyComponent={(
                        <ThemedText>No ratings loaded yet.</ThemedText>
                    )}
              />
          )}
        </ThemedView>
      </ThemedView>
  );
}

function ratingRow(item: RatingResponse) {
  return <RatingResponseCard rating={item} title="User rating" />;
}

const styles = StyleSheet.create({
  container: {
    flex: 1,
    justifyContent: 'center',
    alignItems: 'center',
    paddingTop: 70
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
  title: {
    textAlign: 'center',
    paddingBottom: 30
  },
});
