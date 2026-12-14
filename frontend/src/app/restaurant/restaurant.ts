import { DataProvider, Position } from '../search/search-result';

/** The address to read: the data gives "lat, lon" when it knows no address, which is for the route only. */
export function readableAddress(address: string | undefined): string | undefined {
  return address && !/^-?\d+\.\d+,\s*-?\d+\.\d+$/.test(address) ? address : undefined;
}

/** Opening range of one day, local time of the restaurant, "HH:mm". A close before open ends after midnight. */
export interface OpeningRange {
  readonly open: string;
  readonly close: string;
}

/** Dish one can eat at the restaurant ("À goûter"). */
export interface Dish {
  readonly name: string;
  readonly photoUrl?: string;
}

/** Dish of the menu (shape of feature 002's `MenuItem`); description and price are shown as given. */
export interface MenuItem {
  readonly name: string;
  readonly description?: string;
  readonly price?: string;
}

/**
 * Restaurant as shown by the swipe deck (subset of feature 002's Restaurant).
 * See specs/003-swipe-deck/data-model.md.
 */
export interface Restaurant {
  readonly id: string;
  readonly name: string;
  readonly distanceMeters: number;
  /** Cuisine as shown ("Italien · Pizza"), empty when unknown. */
  readonly cuisine: string;
  /** The raw cuisine of the source ("italian;pizza"), used to pick the fallback photo. */
  readonly cuisineKey?: string;
  readonly keywords: readonly string[];
  readonly priceLevel?: string;
  /** Seven entries indexed like `Date.getUTCDay()`: 0 = Sunday … 6 = Saturday. Empty = closed. */
  readonly weeklyHours: readonly (readonly OpeningRange[])[];
  readonly photoUrl?: string;
  readonly dish?: Dish;
  /** Postal address when known, shown under the name (added at the request of the team; not in spec 003). */
  readonly address?: string;
  /** Coordinates when the data source gives them; the results map needs them. */
  readonly location?: Position;
  /** Website of the restaurant (spec 008). */
  readonly website?: string;
  /** Data providers to mention with the restaurant (spec 009, FR-013). */
  readonly attributions?: readonly DataProvider[];
  /** Menu shown on the back of the card (spec 004). Absent or empty: no "Menu" section. */
  readonly menu?: readonly MenuItem[];
  /** Carried for a future "Appeler" action; not displayed (plan D-04-8). */
  readonly phone?: string;
  /** Why the model picked this restaurant, shown on the card. */
  readonly reason?: string;
}
