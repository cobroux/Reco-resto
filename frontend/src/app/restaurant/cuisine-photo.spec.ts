import { CUISINE_PHOTOS, cuisinePhoto } from './cuisine-photo';

/** The photo files of a cuisine: `pizza`, `pizza-2`, `pizza-3`... */
const filesOf = (cuisine: string) =>
  Object.keys(CUISINE_PHOTOS).filter((file) => file.replace(/-\d+$/, '') === cuisine);

describe('cuisinePhoto', () => {
  it('gives a photo of a known cuisine, with its credit', () => {
    const photo = cuisinePhoto('pizza', 'node/1');

    expect(photo?.url).toMatch(/^\/cuisines\/pizza(-\d+)?\.jpg$/);
    expect(photo?.credit.provider).toContain('Wikimedia Commons');
    expect(photo?.credit.providerUri).toMatch(/^https:\/\/commons\.wikimedia\.org\//);
  });

  it('gives the credit of the photo it shows', () => {
    for (let i = 0; i < 20; i++) {
      const photo = cuisinePhoto('pizza', `node/${i}`);
      const file = photo!.url.replace('/cuisines/', '').replace('.jpg', '');

      expect(photo!.credit).toBe(CUISINE_PHOTOS[file]);
    }
  });

  it('gives the same photo to the same restaurant every time', () => {
    expect(cuisinePhoto('pizza', 'node/42')?.url).toBe(cuisinePhoto('pizza', 'node/42')?.url);
  });

  it('spreads the restaurants of a cuisine over all its photos', () => {
    const urls = new Set(
      Array.from({ length: 60 }, (_, i) => cuisinePhoto('pizza', `node/${i}`)?.url),
    );

    expect(urls.size).toBe(filesOf('pizza').length);
    expect(urls.size).toBeGreaterThanOrEqual(3);
  });

  it('takes the first known cuisine of an OpenStreetMap value with several', () => {
    expect(cuisinePhoto('coffee_shop; italian ;pizza', 'node/1')?.url).toMatch(
      /^\/cuisines\/italian(-\d+)?\.jpg$/,
    );
  });

  it('is case-insensitive and gives nothing for an unknown or missing cuisine', () => {
    expect(cuisinePhoto('Sushi', 'node/1')?.url).toMatch(/^\/cuisines\/sushi(-\d+)?\.jpg$/);
    expect(cuisinePhoto('Française', 'node/1')).toBeUndefined();
    expect(cuisinePhoto('')).toBeUndefined();
    expect(cuisinePhoto(undefined)).toBeUndefined();
  });

  it('works without a seed', () => {
    expect(cuisinePhoto('pizza')?.url).toMatch(/^\/cuisines\/pizza(-\d+)?\.jpg$/);
  });

  it('covers the 30 cuisines the backend can filter on, each with several photos', () => {
    const cuisines = new Set(Object.keys(CUISINE_PHOTOS).map((file) => file.replace(/-\d+$/, '')));

    expect(cuisines.size).toBe(30);
    for (const cuisine of cuisines) {
      expect(filesOf(cuisine).length, cuisine).toBeGreaterThanOrEqual(2);
    }
  });
});
