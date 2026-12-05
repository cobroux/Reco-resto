import { Restaurant } from './restaurant';

/** Address built by the backend when the place has none: "latitude, longitude" with 5 decimals (spec 009, FR-007). */
const COORDINATES_ADDRESS = /^(-?\d+\.\d{5}), (-?\d+\.\d{5})$/;

/**
 * Google Maps route from the user's position to the restaurant (Maps URLs, no API key). The name keeps the
 * destination on the place rather than on the bare
 * address; without an address, the coordinates are targeted alone.
 */
export function googleMapsRouteUrl(restaurant: Pick<Restaurant, 'name' | 'address'>): string {
  const coordinates = restaurant.address?.match(COORDINATES_ADDRESS);
  const destination = coordinates
    ? `${coordinates[1]},${coordinates[2]}`
    : [restaurant.name, restaurant.address].filter(Boolean).join(', ');
  return `https://www.google.com/maps/dir/?api=1&destination=${encodeURIComponent(destination)}`;
}
