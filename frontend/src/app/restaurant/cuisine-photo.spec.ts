import { CUISINE_PHOTOS, cuisinePhoto } from './cuisine-photo';

describe('cuisinePhoto', () => {
  it('gives the photo of a known cuisine, with its credit', () => {
    const photo = cuisinePhoto('pizza');

    expect(photo?.url).toBe('/cuisines/pizza.jpg');
    expect(photo?.credit.provider).toContain('Wikimedia Commons');
    expect(photo?.credit.providerUri).toMatch(/^https:\/\/commons\.wikimedia\.org\//);
  });

  it('takes the first known cuisine of an OpenStreetMap value with several', () => {
    expect(cuisinePhoto('coffee_shop; italian ;pizza')?.url).toBe('/cuisines/italian.jpg');
  });

  it('is case-insensitive and gives nothing for an unknown or missing cuisine', () => {
    expect(cuisinePhoto('Sushi')?.url).toBe('/cuisines/sushi.jpg');
    expect(cuisinePhoto('Française')).toBeUndefined();
    expect(cuisinePhoto('')).toBeUndefined();
    expect(cuisinePhoto(undefined)).toBeUndefined();
  });

  it('covers the 30 cuisines the backend can filter on', () => {
    expect(Object.keys(CUISINE_PHOTOS)).toHaveLength(30);
  });
});
