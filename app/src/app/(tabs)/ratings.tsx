import {ScrollView} from 'react-native';
import {RatingsText, RatingsView, ratingsStyles} from '@/components/ratings/ratings-theme';
import ViewRatingsModule from "@/components/ratings/ViewRatings";
import CreateRatingsModule from "@/components/ratings/CreateRatings";
import UpdateRatingsModule from "@/components/ratings/UpdateRatings";
import ViewRatingModule from "@/components/ratings/ViewSpecificRating";
import ViewDuckRatingsModule from "@/components/ratings/ViewDuckRatings";
import ViewUserRatingsModule from "@/components/ratings/ViewUserRatings";
import ViewDuckRankingModule from "@/components/ratings/ViewDuckRanking";
import UserRatingsModule from "@/components/ratings/UserRatings";
import DeleteRatingModule from "@/components/ratings/DeleteRating";

export default function RatingsScreen() {
  return (
      <ScrollView style={ratingsStyles.scroll} contentContainerStyle={ratingsStyles.screen}>
        <RatingsView style={ratingsStyles.content}>
        <RatingsView style={ratingsStyles.heading}>
        <RatingsText type="title">
          Duck Ratings
        </RatingsText>

        <RatingsText themeColor="textSecondary">
          Create and view duck ratings.
        </RatingsText>
        </RatingsView>

        <RatingsView style={ratingsStyles.grid}>
          <RatingsView style={ratingsStyles.section}>
            <RatingsText type="subtitle">Authenticated user API</RatingsText>
            <RatingsText themeColor="textSecondary">Manage your own ratings with the signed-in account.</RatingsText>
            <UserRatingsModule/>
          </RatingsView>

          <RatingsView style={ratingsStyles.section}>
            <RatingsText type="subtitle">Admin API</RatingsText>
            <RatingsText themeColor="textSecondary">These endpoints require an authenticated administrator.</RatingsText>
          </RatingsView>

          <RatingsView style={ratingsStyles.card}>
            <ViewRatingsModule/>
          </RatingsView>

          <RatingsView style={ratingsStyles.card}>
            <CreateRatingsModule/>
          </RatingsView>
          <RatingsView style={ratingsStyles.card}>
            <UpdateRatingsModule/>
          </RatingsView>
          <RatingsView style={ratingsStyles.card}>
            <ViewRatingModule/>
          </RatingsView>
          <RatingsView style={ratingsStyles.card}>
            <ViewDuckRatingsModule/>
          </RatingsView>
          <RatingsView style={ratingsStyles.card}>
            <ViewUserRatingsModule/>
          </RatingsView>
          <RatingsView style={ratingsStyles.card}>
            <ViewDuckRankingModule/>
          </RatingsView>
          <RatingsView style={ratingsStyles.card}>
            <DeleteRatingModule/>
          </RatingsView>
        </RatingsView>
        </RatingsView>
      </ScrollView>
  );
}
