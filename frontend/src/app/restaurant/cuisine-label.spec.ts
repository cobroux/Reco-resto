import { cuisineLabel } from './cuisine-label';

describe('cuisineLabel', () => {
  it('translates a known OpenStreetMap cuisine', () => {
    expect(cuisineLabel('italian')).toBe('Italien');
    expect(cuisineLabel('steak_house')).toBe('Grillades');
  });

  it('splits a list on ";" and shows at most two cuisines', () => {
    expect(cuisineLabel('italian;pizza')).toBe('Italien · Pizza');
    expect(cuisineLabel('french;pizza;burger')).toBe('Français · Pizza');
  });

  it('ignores case and spaces, and hides what it does not know', () => {
    expect(cuisineLabel(' Italian ; zzz_unknown')).toBe('Italien');
    expect(cuisineLabel('zzz_unknown')).toBe('');
    expect(cuisineLabel(undefined)).toBe('');
  });
});
