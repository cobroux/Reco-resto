import { DataProvider } from '../search/search-result';

/**
 * Photo shown on a card when nothing better exists: one per cuisine the backend can filter on, from Wikimedia Commons
 * (free licences), resized to 800 px in `public/cuisines/`. The credit is shown on the back of the card.
 */
export const CUISINE_PHOTOS: Readonly<Record<string, DataProvider>> = {
  french: { provider: 'Photo : Arnaud 25, CC BY-SA 3.0, Wikimedia Commons', providerUri: 'https://commons.wikimedia.org/wiki/File:B%C5%93uf_bourguignon.JPG' },
  pizza: { provider: 'Photo : Mario56, CC BY-SA 3.0, Wikimedia Commons', providerUri: 'https://commons.wikimedia.org/wiki/File:Margherita_Originale.JPG' },
  italian: { provider: 'Photo : Gerda Arendt, CC0, Wikimedia Commons', providerUri: 'https://commons.wikimedia.org/wiki/File:Vegetable_lasagne,_Hahn.jpg' },
  asian: { provider: 'Photo : PattayaPatrol, CC BY-SA 4.0, Wikimedia Commons', providerUri: 'https://commons.wikimedia.org/wiki/File:DFC_2257_Stir-fried_seafood_spaghetti_with_mussels_shrimp_baby_corn_and_fresh_basil_on_a_white_plate.jpg' },
  japanese: { provider: 'Photo : Ocdp, CC0, Wikimedia Commons', providerUri: 'https://commons.wikimedia.org/wiki/File:Saika_ramen_001.jpg' },
  crepe: { provider: 'Photo : Arnaud 25, CC BY-SA 4.0, Wikimedia Commons', providerUri: 'https://commons.wikimedia.org/wiki/File:Cr%C3%A8pe_bretonne_au_caramel_au_beurre_sal%C3%A9.jpg' },
  burger: { provider: 'Photo : Kurtkaiser, CC0, Wikimedia Commons', providerUri: 'https://commons.wikimedia.org/wiki/File:Cheeseburger_and_fries_2.jpg' },
  chinese: { provider: 'Photo : Băng Tỏa, CC BY-SA 4.0, Wikimedia Commons', providerUri: 'https://commons.wikimedia.org/wiki/File:Dim_sum_at_Yu_Garden_restaurant,_Hamburg.jpg' },
  indian: { provider: 'Photo : Vis M, CC BY-SA 4.0, Wikimedia Commons', providerUri: 'https://commons.wikimedia.org/wiki/File:Fish_curry_thali_Kerala.jpg' },
  seafood: { provider: 'Photo : Arnaud 25, CC BY-SA 4.0, Wikimedia Commons', providerUri: 'https://commons.wikimedia.org/wiki/File:Plateau_de_fruits_de_mer_001.jpg' },
  sushi: { provider: 'Photo : N509FZ, CC BY-SA 4.0, Wikimedia Commons', providerUri: 'https://commons.wikimedia.org/wiki/File:Shichifuku_Nigiri_Sushi_at_Tsukiji_Tamasushi,_Wing_Takanawa_(20230802203124).jpg' },
  steak_house: { provider: 'Photo : Missvain, CC BY 4.0, Wikimedia Commons', providerUri: 'https://commons.wikimedia.org/wiki/File:Reel_and_Brand_-_September_2021_-_Sarah_Stierch_05.jpg' },
  vietnamese: { provider: 'Photo : Andy Li, CC0, Wikimedia Commons', providerUri: 'https://commons.wikimedia.org/wiki/File:Pho_Bo_by_Banh_%26_Mee_in_Kirkgate_Market.jpg' },
  thai: { provider: 'Photo : Andy Li, CC0, Wikimedia Commons', providerUri: 'https://commons.wikimedia.org/wiki/File:Pad_Thai_Noodles_-_Little_Thai,_Brighton_2024-03-21.jpg' },
  kebab: { provider: 'Photo : AleGranholm, CC BY 2.0, Wikimedia Commons', providerUri: 'https://commons.wikimedia.org/wiki/File:D%C3%B6ner_Kebab,_Berlin,_2010_(01).jpg' },
  lebanese: { provider: 'Photo : Gerda Arendt, CC0, Wikimedia Commons', providerUri: 'https://commons.wikimedia.org/wiki/File:Larnaca_Bay,_mezze.jpg' },
  sandwich: { provider: 'Photo : Boulanger: Nat / Photographer: Nat, CC BY-SA 4.0, Wikimedia Commons', providerUri: 'https://commons.wikimedia.org/wiki/File:Sandwichs_classiques.jpg' },
  fish: { provider: 'Photo : E4024, CC BY-SA 4.0, Wikimedia Commons', providerUri: 'https://commons.wikimedia.org/wiki/File:Seabass_(levrek)_and_a_grilled_potato.jpg' },
  mediterranean: { provider: 'Photo : Andy Li, CC0, Wikimedia Commons', providerUri: 'https://commons.wikimedia.org/wiki/File:Beans_on_toast_-_Vios_2024-01-09.jpg' },
  turkish: { provider: 'Photo : Dr. Bernd Gross, CC BY-SA 3.0, Wikimedia Commons', providerUri: 'https://commons.wikimedia.org/wiki/File:Karisik_Meze_Tabagi_-_Vorspeisen.JPG' },
  american: { provider: 'Photo : stu_spivack, CC BY-SA 2.0, Wikimedia Commons', providerUri: 'https://commons.wikimedia.org/wiki/File:Hot_dog_01.jpg' },
  salad: { provider: 'Photo : Shreeram Kushwaha, CC BY 3.0, Wikimedia Commons', providerUri: 'https://commons.wikimedia.org/wiki/File:Veg_Salad_(206383699).jpeg' },
  african: { provider: 'Photo : Noahalorwu, CC BY-SA 4.0, Wikimedia Commons', providerUri: 'https://commons.wikimedia.org/wiki/File:Jollof_Rice_with_Stew.jpg' },
  korean: { provider: 'Photo : Chloe Lim, CC BY 2.0, Wikimedia Commons', providerUri: 'https://commons.wikimedia.org/wiki/File:Bibimbap_7.jpg' },
  tapas: { provider: 'Photo : Kritzolina, CC BY-SA 4.0, Wikimedia Commons', providerUri: 'https://commons.wikimedia.org/wiki/File:Tapas_in_Barcelona_02.jpg' },
  pasta: { provider: 'Photo : Public domain, Wikimedia Commons', providerUri: 'https://commons.wikimedia.org/wiki/File:Spaghetti-prepared.jpg' },
  moroccan: { provider: 'Photo : Houssain tork, CC BY-SA 4.0, Wikimedia Commons', providerUri: 'https://commons.wikimedia.org/wiki/File:Tajine_Moroccan.jpg' },
  portuguese: { provider: 'Photo : valakirka, CC BY-SA 2.0, Wikimedia Commons', providerUri: 'https://commons.wikimedia.org/wiki/File:Bacalhau_%C3%A0_Braga.jpg' },
  brasserie: { provider: 'Photo : Sebleouf, CC BY-SA 4.0, Wikimedia Commons', providerUri: 'https://commons.wikimedia.org/wiki/File:Choucroute_garnie_servie_au_restaurant_Stam,_%C3%A0_Lyon_(mars_2023).jpg' },
  mexican: { provider: 'Photo : Popo le Chien, CC BY-SA 3.0, Wikimedia Commons', providerUri: 'https://commons.wikimedia.org/wiki/File:Tacos_2.jpg' },
};

/** The photo of the first known cuisine of an OpenStreetMap `cuisine` value ("coffee_shop;italian"), with its credit. */
export function cuisinePhoto(
  cuisine: string | undefined,
): { readonly url: string; readonly credit: DataProvider } | undefined {
  for (const part of (cuisine ?? '').split(';')) {
    const key = part.trim().toLowerCase();
    if (Object.hasOwn(CUISINE_PHOTOS, key)) {
      return { url: `/cuisines/${key}.jpg`, credit: CUISINE_PHOTOS[key] };
    }
  }
  return undefined;
}
