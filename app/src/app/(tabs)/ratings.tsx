import {ScrollView} from 'react-native';
import {RatingsText, RatingsView, ratingsStyles} from '@/components/ratings/ratings-theme';
import ViewDuckRankingModule from "@/components/ratings/ViewDuckRanking";
import UserRatingsModule from "@/components/ratings/UserRatings";

export default function RatingsScreen() {
  return (
      <ScrollView style={ratingsStyles.scroll} contentContainerStyle={ratingsStyles.screen}>
        <RatingsView style={ratingsStyles.content}>
        <RatingsView style={ratingsStyles.heading}>
        <RatingsText type="title" accessibilityRole="header">
          Duck Ratings
        </RatingsText>

        <RatingsText themeColor="textSecondary">
          Create and view duck ratings.
        </RatingsText>
        </RatingsView>

        <RatingsView style={ratingsStyles.grid}>
          <RatingsView style={ratingsStyles.section}>
            <UserRatingsModule/>
          </RatingsView>

          <RatingsView style={ratingsStyles.card}>
            <ViewDuckRankingModule/>
          </RatingsView>
        </RatingsView>
        </RatingsView>
      </ScrollView>
  );
}
