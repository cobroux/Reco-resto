/** French names of the OpenStreetMap `cuisine` values the data holds most (the first 90 cover 95 % of the tags). */
const LABELS: Readonly<Record<string, string>> = {
  french: 'Français', pizza: 'Pizza', regional: 'Régional', italian: 'Italien', asian: 'Asiatique',
  japanese: 'Japonais', crepe: 'Crêpes', burger: 'Burger', chinese: 'Chinois', indian: 'Indien',
  seafood: 'Fruits de mer', sushi: 'Sushi', steak_house: 'Grillades', thai: 'Thaï', vietnamese: 'Vietnamien',
  kebab: 'Kebab', lebanese: 'Libanais', sandwich: 'Sandwich', fish: 'Poisson', mediterranean: 'Méditerranéen',
  coffee_shop: 'Café', local: 'Local', american: 'Américain', salad: 'Salades', korean: 'Coréen',
  tapas: 'Tapas', african: 'Africain', pasta: 'Pâtes', fine_dining: 'Gastronomique', moroccan: 'Marocain',
  international: 'International', ice_cream: 'Glaces', italian_pizza: 'Pizza', portuguese: 'Portugais',
  brasserie: 'Brasserie', grill: 'Grillades', european: 'Européen', traditional: 'Traditionnel',
  chicken: 'Poulet', mexican: 'Mexicain', bistro: 'Bistrot', barbecue: 'Barbecue', couscous: 'Couscous',
  ramen: 'Ramen', pancake: 'Crêpes', friture: 'Friture', greek: 'Grec', oriental: 'Oriental',
  spanish: 'Espagnol', brunch: 'Brunch', arab: 'Arabe', breakfast: 'Petit-déjeuner', dessert: 'Desserts',
  tea: 'Salon de thé', fish_and_chips: 'Fish and chips', savory_pancakes: 'Galettes', tacos: 'Tacos',
  noodle: 'Nouilles', brazilian: 'Brésilien', caribbean: 'Antillais', poke: 'Poké', argentinian: 'Argentin',
  peruvian: 'Péruvien', buffet: 'Buffet', tunisian: 'Tunisien', cake: 'Pâtisserie', pakistani: 'Pakistanais',
  meat: 'Viandes', syrian: 'Syrien', snack: 'Snack', cambodian: 'Cambodgien', fast_food: 'Restauration rapide',
  ethiopian: 'Éthiopien', tibetan: 'Tibétain', corsican: 'Corse', fries: 'Frites', gastronomique: 'Gastronomique',
  diner: 'Diner', georgian: 'Géorgien', 'tex-mex': 'Tex-Mex', deli: 'Traiteur', persian: 'Persan',
  afghan: 'Afghan', alsatian: 'Alsacien', fusion: 'Fusion', bagel: 'Bagels', armenian: 'Arménien',
  nepalese: 'Népalais',
};

/**
 * The cuisine of an OpenStreetMap `cuisine` value ("italian;pizza") as shown on a card: "Italien · Pizza".
 * At most two cuisines; a value not in the table is left out rather than shown raw. Empty when none is known.
 */
export function cuisineLabel(cuisine: string | undefined): string {
  const labels = (cuisine ?? '')
    .split(';')
    .map((part) => LABELS[part.trim().toLowerCase()])
    .filter((label, index, all) => label && all.indexOf(label) === index);
  return labels.slice(0, 2).join(' · ');
}
