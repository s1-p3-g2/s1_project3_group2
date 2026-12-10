import { Image } from 'expo-image';
import { StyleSheet, Text, View } from 'react-native';
import {Colors} from "@/constants/theme";

type DuckProfileProps = {
  name: string;
  imageLink: string;
  description: string;
  ratingScore: number;
  creatorId: number;
  position: number | null;
};

export function DuckProfile({
  name,
  imageLink,
  description,
  ratingScore,
  creatorId,
  position,
}: DuckProfileProps) {
  return (
    <View style={styles.card}>
      <Image
        source={{ uri: imageLink }}
        style={styles.image}
        contentFit="cover"
        accessibilityLabel={`${name}, rubber duck`}
      />
      <Text>"Duck Profile"</Text>
      <Text style={styles.name}>{name}</Text>
      <Text>{description}</Text>
      <Text>Rating: {ratingScore}</Text>
      <Text>Creator ID: {creatorId}</Text>
      <Text>Rank: {position ?? 'Unranked'}</Text>
    </View>
  );
}
const styles = StyleSheet.create({
    card: {
        backgroundColor: Colors.light.backgroundElement,
        borderColor: Colors.light.border,
        borderWidth: 1,
        borderRadius: 16,
        padding: 12,
        gap: 8,
    },
    image: {
        width: '100%',
        height: 180,
        borderRadius: 12,
    },
    name: {
        color: Colors.light.text,
        fontSize: 18,
        fontWeight: '700',
    },
});
