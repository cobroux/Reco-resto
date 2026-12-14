import { DataProvider } from '../search/search-result';

/**
 * Photos shown on a card when nothing better exists: two or three per cuisine the backend can filter on (`pizza`,
 * `pizza-2`...), from Wikimedia Commons (free licences), resized to 800 px in `public/cuisines/`. The credit is shown on the back of the card.
 */
export const CUISINE_PHOTOS: Readonly<Record<string, DataProvider>> = {
  french: {
    provider: 'Photo : Arnaud 25, CC BY-SA 3.0, Wikimedia Commons',
    providerUri: 'https://commons.wikimedia.org/wiki/File:B%C5%93uf_bourguignon.JPG',
  },
  pizza: {
    provider: 'Photo : Mario56, CC BY-SA 3.0, Wikimedia Commons',
    providerUri: 'https://commons.wikimedia.org/wiki/File:Margherita_Originale.JPG',
  },
  italian: {
    provider: 'Photo : Gerda Arendt, CC0, Wikimedia Commons',
    providerUri: 'https://commons.wikimedia.org/wiki/File:Vegetable_lasagne,_Hahn.jpg',
  },
  asian: {
    provider: 'Photo : PattayaPatrol, CC BY-SA 4.0, Wikimedia Commons',
    providerUri:
      'https://commons.wikimedia.org/wiki/File:DFC_2257_Stir-fried_seafood_spaghetti_with_mussels_shrimp_baby_corn_and_fresh_basil_on_a_white_plate.jpg',
  },
  japanese: {
    provider: 'Photo : Ocdp, CC0, Wikimedia Commons',
    providerUri: 'https://commons.wikimedia.org/wiki/File:Saika_ramen_001.jpg',
  },
  crepe: {
    provider: 'Photo : Arnaud 25, CC BY-SA 4.0, Wikimedia Commons',
    providerUri:
      'https://commons.wikimedia.org/wiki/File:Cr%C3%A8pe_bretonne_au_caramel_au_beurre_sal%C3%A9.jpg',
  },
  burger: {
    provider: 'Photo : Kurtkaiser, CC0, Wikimedia Commons',
    providerUri: 'https://commons.wikimedia.org/wiki/File:Cheeseburger_and_fries_2.jpg',
  },
  chinese: {
    provider: 'Photo : Băng Tỏa, CC BY-SA 4.0, Wikimedia Commons',
    providerUri:
      'https://commons.wikimedia.org/wiki/File:Dim_sum_at_Yu_Garden_restaurant,_Hamburg.jpg',
  },
  indian: {
    provider: 'Photo : Vis M, CC BY-SA 4.0, Wikimedia Commons',
    providerUri: 'https://commons.wikimedia.org/wiki/File:Fish_curry_thali_Kerala.jpg',
  },
  seafood: {
    provider: 'Photo : Arnaud 25, CC BY-SA 4.0, Wikimedia Commons',
    providerUri: 'https://commons.wikimedia.org/wiki/File:Plateau_de_fruits_de_mer_001.jpg',
  },
  sushi: {
    provider: 'Photo : N509FZ, CC BY-SA 4.0, Wikimedia Commons',
    providerUri:
      'https://commons.wikimedia.org/wiki/File:Shichifuku_Nigiri_Sushi_at_Tsukiji_Tamasushi,_Wing_Takanawa_(20230802203124).jpg',
  },
  steak_house: {
    provider: 'Photo : Missvain, CC BY 4.0, Wikimedia Commons',
    providerUri:
      'https://commons.wikimedia.org/wiki/File:Reel_and_Brand_-_September_2021_-_Sarah_Stierch_05.jpg',
  },
  vietnamese: {
    provider: 'Photo : Andy Li, CC0, Wikimedia Commons',
    providerUri:
      'https://commons.wikimedia.org/wiki/File:Pho_Bo_by_Banh_%26_Mee_in_Kirkgate_Market.jpg',
  },
  thai: {
    provider: 'Photo : Andy Li, CC0, Wikimedia Commons',
    providerUri:
      'https://commons.wikimedia.org/wiki/File:Pad_Thai_Noodles_-_Little_Thai,_Brighton_2024-03-21.jpg',
  },
  kebab: {
    provider: 'Photo : AleGranholm, CC BY 2.0, Wikimedia Commons',
    providerUri: 'https://commons.wikimedia.org/wiki/File:D%C3%B6ner_Kebab,_Berlin,_2010_(01).jpg',
  },
  lebanese: {
    provider: 'Photo : Gerda Arendt, CC0, Wikimedia Commons',
    providerUri: 'https://commons.wikimedia.org/wiki/File:Larnaca_Bay,_mezze.jpg',
  },
  sandwich: {
    provider: 'Photo : Boulanger: Nat / Photographer: Nat, CC BY-SA 4.0, Wikimedia Commons',
    providerUri: 'https://commons.wikimedia.org/wiki/File:Sandwichs_classiques.jpg',
  },
  fish: {
    provider: 'Photo : E4024, CC BY-SA 4.0, Wikimedia Commons',
    providerUri:
      'https://commons.wikimedia.org/wiki/File:Seabass_(levrek)_and_a_grilled_potato.jpg',
  },
  mediterranean: {
    provider: 'Photo : Andy Li, CC0, Wikimedia Commons',
    providerUri: 'https://commons.wikimedia.org/wiki/File:Beans_on_toast_-_Vios_2024-01-09.jpg',
  },
  turkish: {
    provider: 'Photo : Dr. Bernd Gross, CC BY-SA 3.0, Wikimedia Commons',
    providerUri: 'https://commons.wikimedia.org/wiki/File:Karisik_Meze_Tabagi_-_Vorspeisen.JPG',
  },
  american: {
    provider: 'Photo : stu_spivack, CC BY-SA 2.0, Wikimedia Commons',
    providerUri: 'https://commons.wikimedia.org/wiki/File:Hot_dog_01.jpg',
  },
  salad: {
    provider: 'Photo : Shreeram Kushwaha, CC BY 3.0, Wikimedia Commons',
    providerUri: 'https://commons.wikimedia.org/wiki/File:Veg_Salad_(206383699).jpeg',
  },
  african: {
    provider: 'Photo : Noahalorwu, CC BY-SA 4.0, Wikimedia Commons',
    providerUri: 'https://commons.wikimedia.org/wiki/File:Jollof_Rice_with_Stew.jpg',
  },
  korean: {
    provider: 'Photo : Chloe Lim, CC BY 2.0, Wikimedia Commons',
    providerUri: 'https://commons.wikimedia.org/wiki/File:Bibimbap_7.jpg',
  },
  tapas: {
    provider: 'Photo : Kritzolina, CC BY-SA 4.0, Wikimedia Commons',
    providerUri: 'https://commons.wikimedia.org/wiki/File:Tapas_in_Barcelona_02.jpg',
  },
  pasta: {
    provider: 'Photo : Public domain, Wikimedia Commons',
    providerUri: 'https://commons.wikimedia.org/wiki/File:Spaghetti-prepared.jpg',
  },
  moroccan: {
    provider: 'Photo : Houssain tork, CC BY-SA 4.0, Wikimedia Commons',
    providerUri: 'https://commons.wikimedia.org/wiki/File:Tajine_Moroccan.jpg',
  },
  portuguese: {
    provider: 'Photo : valakirka, CC BY-SA 2.0, Wikimedia Commons',
    providerUri: 'https://commons.wikimedia.org/wiki/File:Bacalhau_%C3%A0_Braga.jpg',
  },
  brasserie: {
    provider: 'Photo : Sebleouf, CC BY-SA 4.0, Wikimedia Commons',
    providerUri:
      'https://commons.wikimedia.org/wiki/File:Choucroute_garnie_servie_au_restaurant_Stam,_%C3%A0_Lyon_(mars_2023).jpg',
  },
  mexican: {
    provider: 'Photo : Popo le Chien, CC BY-SA 3.0, Wikimedia Commons',
    providerUri: 'https://commons.wikimedia.org/wiki/File:Tacos_2.jpg',
  },
  'french-2': {
    provider: 'Photo : Arnaud 25, CC BY-SA 4.0, Wikimedia Commons',
    providerUri: 'https://commons.wikimedia.org/wiki/File:B%C5%93uf_bourguignon_06.JPG',
  },
  'french-3': {
    provider: 'Photo : Asamboi, CC BY-SA 4.0, Wikimedia Commons',
    providerUri: 'https://commons.wikimedia.org/wiki/File:Boeuf_Bourguignon_Paris_Beaubourg.jpg',
  },
  'pizza-2': {
    provider: 'Photo : ノボホショコロトソ, CC BY 4.0, Wikimedia Commons',
    providerUri:
      'https://commons.wikimedia.org/wiki/File:Pizza_Margherita_%E3%83%94%E3%82%B6%E3%83%BB%E3%83%9E%E3%83%AB%E3%82%B2%E3%83%AA%E3%83%BC%E3%82%BF.jpg',
  },
  'pizza-3': {
    provider: 'Photo : Shisma, CC BY 4.0, Wikimedia Commons',
    providerUri: 'https://commons.wikimedia.org/wiki/File:Margherita_pizza_on_plate.jpg',
  },
  'italian-2': {
    provider: 'Photo : Lillottama, CC BY-SA 4.0, Wikimedia Commons',
    providerUri:
      'https://commons.wikimedia.org/wiki/File:Lasagne_at_Nick%27s_Italian_Restaurant,_Mcleodganj.jpg',
  },
  'italian-3': {
    provider: 'Photo : Manfred&amp;Barbara Aulbach, CC BY-SA 3.0, Wikimedia Commons',
    providerUri: 'https://commons.wikimedia.org/wiki/File:Lasagne_%2B_Gr%C3%BCner_Salat.jpg',
  },
  'japanese-2': {
    provider: 'Photo : Ocdp, CC0, Wikimedia Commons',
    providerUri: 'https://commons.wikimedia.org/wiki/File:Ramen_Jump_002.jpg',
  },
  'japanese-3': {
    provider: 'Photo : Vyacheslav Argenberg, CC BY 4.0, Wikimedia Commons',
    providerUri:
      'https://commons.wikimedia.org/wiki/File:Japanese_Ramen_Noodle_Soup,_Bangkok,_Thailand.jpg',
  },
  'crepe-2': {
    provider: 'Photo : Kamel15, CC BY-SA 3.0, Wikimedia Commons',
    providerUri: 'https://commons.wikimedia.org/wiki/File:Roscoff_2008_PD_30.JPG',
  },
  'burger-2': {
    provider: 'Photo : Renee Comet (photographer), Public domain, Wikimedia Commons',
    providerUri: 'https://commons.wikimedia.org/wiki/File:Cheeseburger.jpg',
  },
  'chinese-2': {
    provider: 'Photo : Pauloleong2002, CC BY-SA 4.0, Wikimedia Commons',
    providerUri: 'https://commons.wikimedia.org/wiki/File:Dim_sum_1.jpg',
  },
  'chinese-3': {
    provider: 'Photo : Pauloleong2002, CC BY-SA 4.0, Wikimedia Commons',
    providerUri: 'https://commons.wikimedia.org/wiki/File:Dim_sum_5.jpg',
  },
  'indian-2': {
    provider: 'Photo : Billjones94, CC BY-SA 4.0, Wikimedia Commons',
    providerUri:
      'https://commons.wikimedia.org/wiki/File:Pure_Indian_dish_containing_Tandoori_Rooti,_rice,_vegetables_curry_and_others.jpg',
  },
  'indian-3': {
    provider: 'Photo : 03Ani03, CC BY-SA 4.0, Wikimedia Commons',
    providerUri: 'https://commons.wikimedia.org/wiki/File:Indian_Thali_2024.jpg',
  },
  'seafood-2': {
    provider: 'Photo : Benreis, CC BY-SA 4.0, Wikimedia Commons',
    providerUri:
      'https://commons.wikimedia.org/wiki/File:Assiette_de_fruits_de_mer_March%C3%A9_des_Capucins_Bordeaux_(3).jpg',
  },
  'seafood-3': {
    provider: 'Photo : I99pema, CC BY-SA 4.0, Wikimedia Commons',
    providerUri: 'https://commons.wikimedia.org/wiki/File:Skaldjursplat%C3%A5.jpg',
  },
  'sushi-2': {
    provider: 'Photo : Tim Reckmann from Hamm, Deutschland, CC BY 2.0, Wikimedia Commons',
    providerUri: 'https://commons.wikimedia.org/wiki/File:Nigiri_Sushi_(25966163204).jpg',
  },
  'sushi-3': {
    provider: 'Photo : Missvain, CC BY 4.0, Wikimedia Commons',
    providerUri:
      'https://commons.wikimedia.org/wiki/File:Sky_Terrace_Sushi_Bar_-_July_2021_-_Sarah_Stierch_5.jpg',
  },
  'steak_house-2': {
    provider: 'Photo : Missvain, CC BY 4.0, Wikimedia Commons',
    providerUri:
      'https://commons.wikimedia.org/wiki/File:Steak_frites_at_The_Bar_at_MacArthur_Place_in_Sonoma_-_Sarah_Stierch.jpg',
  },
  'steak_house-3': {
    provider: 'Photo : LuvsMG481, CC BY-SA 4.0, Wikimedia Commons',
    providerUri: 'https://commons.wikimedia.org/wiki/File:Steak_frites_-_yummy.jpg',
  },
  'vietnamese-2': {
    provider: 'Photo : Kritzolina, CC BY-SA 4.0, Wikimedia Commons',
    providerUri:
      'https://commons.wikimedia.org/wiki/File:Ph%E1%BB%9F_b%C3%B2_in_a_German_restaurant_02.jpg',
  },
  'vietnamese-3': {
    provider: 'Photo : Andy Li, CC0, Wikimedia Commons',
    providerUri:
      'https://commons.wikimedia.org/wiki/File:Beef_noodle_soup_(Ph%E1%BB%9F_b%C3%B2)_-_Pho_Hanoi_Authentic_2024-12-01.jpg',
  },
  'thai-2': {
    provider: 'Photo : Andy Li, CC0, Wikimedia Commons',
    providerUri: 'https://commons.wikimedia.org/wiki/File:Pad_Thai_with_Pork_-_Unithai.jpg',
  },
  'kebab-2': {
    provider: 'Photo : Amin Noubahar, CC BY-SA 4.0, Wikimedia Commons',
    providerUri: 'https://commons.wikimedia.org/wiki/File:Kebab_Gerashi.jpg',
  },
  'kebab-3': {
    provider: 'Photo : Andy Li, CC0, Wikimedia Commons',
    providerUri:
      'https://commons.wikimedia.org/wiki/File:D%C3%B6ner_Kebab_Wrap_-_What_The_Pitta.jpg',
  },
  'lebanese-2': {
    provider: 'Photo : Vyacheslav Argenberg, CC BY 4.0, Wikimedia Commons',
    providerUri: 'https://commons.wikimedia.org/wiki/File:Syria,_Al-Husn,_Arabic_meze_or_mezze.jpg',
  },
  'sandwich-2': {
    provider: 'Photo : Boulanger: Nat / Photographer: Nat, CC BY-SA 4.0, Wikimedia Commons',
    providerUri: 'https://commons.wikimedia.org/wiki/File:Sandwich_jambon-beurre.jpg',
  },
  'sandwich-3': {
    provider: 'Photo : lazy fri13th, CC BY 2.0, Wikimedia Commons',
    providerUri: 'https://commons.wikimedia.org/wiki/File:Jambon-beurre.jpg',
  },
  'fish-2': {
    provider: 'Photo : Misaochan2, CC BY 4.0, Wikimedia Commons',
    providerUri: 'https://commons.wikimedia.org/wiki/File:Grilled_swordfish.jpg',
  },
  'fish-3': {
    provider: 'Photo : Geoffreyrabbit, CC BY-SA 4.0, Wikimedia Commons',
    providerUri: 'https://commons.wikimedia.org/wiki/File:Grilled_fish_with_side_dish.jpg',
  },
  'mediterranean-2': {
    provider: 'Photo : Andy Li, CC0, Wikimedia Commons',
    providerUri:
      'https://commons.wikimedia.org/wiki/File:Soup_of_the_day_(carrot_and_potato)_-_Vios_2024-01-09.jpg',
  },
  'turkish-2': {
    provider: 'Photo : E4024, CC BY-SA 4.0, Wikimedia Commons',
    providerUri: 'https://commons.wikimedia.org/wiki/File:Starter_dish_in_Turkey.jpg',
  },
  'turkish-3': {
    provider: 'Photo : E4024, CC BY-SA 4.0, Wikimedia Commons',
    providerUri: 'https://commons.wikimedia.org/wiki/File:Mezes_turcos.jpg',
  },
  'african-2': {
    provider: "Photo : Ei'eke, CC BY-SA 4.0, Wikimedia Commons",
    providerUri: 'https://commons.wikimedia.org/wiki/File:A_Nigeria_Jollof_Rice_with_chicken.jpg',
  },
  'korean-2': {
    provider: 'Photo : abex (a flickr user), CC BY-SA 2.0, Wikimedia Commons',
    providerUri: 'https://commons.wikimedia.org/wiki/File:Korean.food-Bibimbap-02.jpg',
  },
  'korean-3': {
    provider: 'Photo : Andy Li, CC0, Wikimedia Commons',
    providerUri:
      'https://commons.wikimedia.org/wiki/File:Seoul_Bibimbap_(beef)_-_Time_For_Kimchi.jpg',
  },
  'tapas-2': {
    provider: 'Photo : Toben, CC BY-SA 4.0, Wikimedia Commons',
    providerUri: 'https://commons.wikimedia.org/wiki/File:Spanish_Tapas.jpg',
  },
  'tapas-3': {
    provider: 'Photo : David Adam Kess, CC BY-SA 4.0, Wikimedia Commons',
    providerUri:
      'https://commons.wikimedia.org/wiki/File:A_plate_of_tapas_in_the_Andes,_Finca_Yaruqui_Embajada_de_Espa%C3%B1a_en_Ecuador,_Spain_Consulate_2019_event.jpg',
  },
  'pasta-2': {
    provider: 'Photo : Amin, CC BY-SA 4.0, Wikimedia Commons',
    providerUri: 'https://commons.wikimedia.org/wiki/File:Spaghetti_alla_Carbonara_2.jpg',
  },
  'pasta-3': {
    provider: 'Photo : Noblige, CC BY-SA 2.5, Wikimedia Commons',
    providerUri: 'https://commons.wikimedia.org/wiki/File:Spaghetti_bolognese.jpg',
  },
  'moroccan-2': {
    provider: 'Photo : Marco Almbauer, CC BY-SA 4.0, Wikimedia Commons',
    providerUri: 'https://commons.wikimedia.org/wiki/File:Moroccan_tajine_with_meat.jpg',
  },
  'moroccan-3': {
    provider: 'Photo : Jafri Ali, CC BY-SA 4.0, Wikimedia Commons',
    providerUri: 'https://commons.wikimedia.org/wiki/File:Tajines_in_a_pottery_shop_in_Morocco.jpg',
  },
  'portuguese-2': {
    provider: 'Photo : Unknown authorUnknown author, CC BY 4.0, Wikimedia Commons',
    providerUri: 'https://commons.wikimedia.org/wiki/File:Pataniscas_de_Bacalhau.jpg',
  },
  'portuguese-3': {
    provider: 'Photo : Marek Ślusarczyk (Tupungato), CC BY 3.0, Wikimedia Commons',
    providerUri:
      'https://commons.wikimedia.org/wiki/File:008_Bacalhau_com_natas_serving_in_a_restaurant_in_Coimbra,_Portugal_-_Portuguese_cuisine_dish.jpg',
  },
  'brasserie-2': {
    provider: 'Photo : MOs810, CC BY-SA 4.0, Wikimedia Commons',
    providerUri:
      'https://commons.wikimedia.org/wiki/File:Choucroute_garnie_(bigos_alzacki)_Poznan.jpg',
  },
  'brasserie-3': {
    provider: 'Photo : Arnaud 25, CC BY-SA 4.0, Wikimedia Commons',
    providerUri: 'https://commons.wikimedia.org/wiki/File:Choucroute_alsacienne_garnie.JPG',
  },
  'mexican-2': {
    provider: 'Photo : Eugene Kim, CC BY 2.0, Wikimedia Commons',
    providerUri:
      'https://commons.wikimedia.org/wiki/File:Lamb_Barbacoa_Tacos_with_Mango_Salsa_and_Cilantro_Rice.jpg',
  },
  'mexican-3': {
    provider: 'Photo : Alan Levine, CC0, Wikimedia Commons',
    providerUri: 'https://commons.wikimedia.org/wiki/File:10_Two_Tacos_For_Two_of_Us.jpg',
  },
  'asian-2': {
    provider: 'Photo : Alpha from Melbourne, Australia, CC BY-SA 2.0, Wikimedia Commons',
    providerUri:
      'https://commons.wikimedia.org/wiki/File:Shredded_Duck_with_Beansprouts_-_Little_Beijing_AUD45.80_2-dish_set_(4713830119).jpg',
  },
  'american-2': {
    provider: 'Photo : Benimoto, CC BY 2.0, Wikimedia Commons',
    providerUri: 'https://commons.wikimedia.org/wiki/File:My_hot_dog_at_Hot_Doug%27s.jpg',
  },
  'salad-2': {
    provider: 'Photo : Acabashi, CC BY-SA 4.0, Wikimedia Commons',
    providerUri:
      'https://commons.wikimedia.org/wiki/File:Pork_and_chicken_doner_kebab_with_salad_Pitta_Corner_Wood_Green_High_Road_Haringey_London_England.jpg',
  },
};

/** Photo files of each cuisine: `pizza`, then `pizza-2`, `pizza-3`... in the order of {@link CUISINE_PHOTOS}. */
const FILES_BY_CUISINE = Object.keys(CUISINE_PHOTOS).reduce((files, file) => {
  const cuisine = file.replace(/-\d+$/, '');
  files.set(cuisine, [...(files.get(cuisine) ?? []), file]);
  return files;
}, new Map<string, string[]>());

/** A stable number of a text, so that a restaurant always gets the same photo. */
const hash = (text: string) =>
  [...text].reduce((sum, char) => (sum * 31 + char.codePointAt(0)!) >>> 0, 0);

/**
 * A photo of the first known cuisine of an OpenStreetMap `cuisine` value ("coffee_shop;italian"), with its credit.
 * The cuisine has several photos: the `seed` (the restaurant id) picks one, always the same for a restaurant, so a deck
 * does not show the same photo on every card of a cuisine.
 */
export function cuisinePhoto(
  cuisine: string | undefined,
  seed = '',
): { readonly url: string; readonly credit: DataProvider } | undefined {
  for (const part of (cuisine ?? '').split(';')) {
    const files = FILES_BY_CUISINE.get(part.trim().toLowerCase());
    if (files) {
      const file = files[hash(seed) % files.length];
      return { url: `/cuisines/${file}.jpg`, credit: CUISINE_PHOTOS[file] };
    }
  }
  return undefined;
}
