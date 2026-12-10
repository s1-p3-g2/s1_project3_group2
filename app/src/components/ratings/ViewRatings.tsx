import {ActivityIndicator, Button, FlatList, StyleSheet} from "react-native";
import {getRatings, RatingResponse} from "@/services/ratings-api";
import {useState} from "react";
import {RatingsText as ThemedText, RatingsView as ThemedView, ratingsColors, ratingsStyles} from "./ratings-theme";
import {RatingResponseCard} from "./RatingResponseCard";
import {BottomTabInset, MaxContentWidth, Spacing} from "@/constants/theme";

export default function ViewRatingsModule() {
  const [ratings, setRatings] = useState<RatingResponse[]>([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  /**
   * Effect callback function
   * Sets useStates defined above and calls api service method
   */
  async function viewRatings() {
    try {
      setLoading(true);
      setError(null);

      const results = await getRatings();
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
              color={ratingsColors.primary}
              title={"Get Ratings"}
              onPress={viewRatings}
              disabled={loading}
            />
          {loading && <ActivityIndicator />}

          {error && <ThemedText themeColor="textSecondary">Error: {error}</ThemedText>}

          {!loading && !error && (
              <ThemedText>Total ratings: {ratings.length}</ThemedText>
          )}

          {!loading && !error && ratings.length > 0 && (
              <FlatList
                  style={ratingsStyles.listViewport}
                  contentContainerStyle={ratingsStyles.list}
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
  return <RatingResponseCard rating={item} title="Admin rating" />;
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
    paddingHorizontal: Spacing.four,
    alignItems: 'center',
    gap: Spacing.three,
    paddingBottom: BottomTabInset + Spacing.three,
    maxWidth: MaxContentWidth,
  },
  title: {
    textAlign: 'center',
    paddingBottom: 30
  },
});
