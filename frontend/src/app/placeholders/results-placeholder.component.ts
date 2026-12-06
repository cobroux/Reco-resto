import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  ElementRef,
  Injector,
  afterNextRender,
  computed,
  inject,
  signal,
} from '@angular/core';
import { RouterLink } from '@angular/router';
import { focusTitle } from '../focus-title';
import { DECK_TEXTS, RESULTS_TEXTS } from '../deck/deck.texts';
import { ReactionKind } from '../deck/deck.types';
import { DataAttributionsComponent } from '../restaurant/data-attributions/data-attributions.component';
import { RestaurantDetailComponent } from '../restaurant/restaurant-detail/restaurant-detail.component';
import { RestaurantTileComponent } from '../restaurant/restaurant-tile/restaurant-tile.component';
import { RestaurantView, toRestaurantView } from '../restaurant/restaurant-view';
import { googleMapsRouteUrl } from '../restaurant/google-maps';
import { SearchResultStore } from '../search/search-result.store';
import { SessionReactionsService } from '../session/session-reactions.service';

/** How long the hearts last after a choice (value of the Claude Design mockup). */
const BURST_MS = 1500;

/** Hearts of the burst: an angle, a colour and a staggered animation, as in the mockup. */
const HEARTS = Array.from({ length: 12 }, (_, i) => ({
  angle: i * 30 + 6,
  pink: i % 3 === 0,
  duration: 900 + (i % 4) * 120,
  delay: (i % 3) * 60,
}));

interface ResultItem extends RestaurantView {
  readonly kind: ReactionKind;
}

/** Results screen: the "Miam" of the session, the choice ("On y va") and the "Pas miam" (feature 005). */
@Component({
  selector: 'app-results-placeholder',
  templateUrl: './results-placeholder.component.html',
  styleUrl: './results-placeholder.component.css',
  imports: [
    RouterLink,
    DataAttributionsComponent,
    RestaurantDetailComponent,
    RestaurantTileComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ResultsPlaceholderComponent {
  private readonly session = inject(SessionReactionsService);
  private readonly searchResult = inject(SearchResultStore);
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef).nativeElement;
  private readonly injector = inject(Injector);

  protected readonly texts = DECK_TEXTS;
  protected readonly results = RESULTS_TEXTS;
  protected readonly mapsUrl = googleMapsRouteUrl;
  protected readonly hearts = HEARTS;

  protected readonly expandedId = signal<string | null>(null);
  protected readonly burstOn = signal(false);
  /** Null until the user toggles the list: it is then open only when there is no "Miam". */
  private readonly nopeToggled = signal<boolean | null>(null);
  private burstTimer: ReturnType<typeof setTimeout> | undefined;

  private readonly items = computed<readonly ResultItem[]>(() => {
    const targetDateTime = this.searchResult.result()?.targetDateTime ?? '';
    return this.session.reactions().flatMap((reaction) => {
      const restaurant = this.session.restaurant(reaction.restaurantId);
      if (!restaurant) {
        return [];
      }
      return [{ ...toRestaurantView(restaurant, targetDateTime), kind: reaction.kind }];
    });
  });

  /** The picked restaurant, else the first "Miam". */
  protected readonly top = computed(() => {
    const liked = this.items().filter((item) => item.kind !== 'disliked');
    return liked.find((item) => item.kind === 'picked') ?? liked[0] ?? null;
  });
  protected readonly decided = computed(() => this.top()?.kind === 'picked');
  protected readonly others = computed(() =>
    this.items().filter((item) => item.kind === 'liked' && item !== this.top()),
  );
  protected readonly nopes = computed(() =>
    this.items().filter((item) => item.kind === 'disliked'),
  );
  /** Providers of the "Pas miam" rows, each once; only used without a tile, which carries its own mention. */
  protected readonly nopeAttributions = computed(() => [
    ...new Map(
      this.nopes()
        .flatMap((item) => item.restaurant.attributions ?? [])
        .map((data) => [data.provider, data]),
    ).values(),
  ]);
  /** Device position of the search, shown on the map of the top card. */
  protected readonly userPosition = computed(
    () => this.searchResult.result()?.userPosition ?? null,
  );
  protected readonly nopeOpen = computed(() => this.nopeToggled() ?? this.top() === null);

  protected readonly title = computed(() => {
    const top = this.top();
    if (!top) {
      return RESULTS_TEXTS.emptyTitle;
    }
    if (this.decided()) {
      return RESULTS_TEXTS.decided(top.restaurant.name);
    }
    const count = this.items().filter((item) => item.kind !== 'disliked').length;
    return RESULTS_TEXTS.title(count, this.searchResult.result()?.momentLabel ?? null);
  });
  protected readonly subtitle = computed(() => {
    if (!this.top()) {
      return RESULTS_TEXTS.emptySubtitle;
    }
    return this.decided() ? RESULTS_TEXTS.decidedSubtitle : RESULTS_TEXTS.chooseSubtitle;
  });

  constructor() {
    inject(DestroyRef).onDestroy(() => clearTimeout(this.burstTimer));
  }

  protected toggleDetail(id: string): void {
    this.expandedId.update((current) => (current === id ? null : id));
  }

  protected toggleNope(): void {
    this.nopeToggled.set(!this.nopeOpen());
  }

  /** The pressed button moves or disappears: the title, which has just changed, takes the focus. */
  private react(id: string, kind: ReactionKind): void {
    this.session.setReaction(id, kind);
    afterNextRender(() => focusTitle(this.host), { injector: this.injector });
  }

  protected pick(id: string): void {
    this.react(id, 'picked');
    this.burstOn.set(true);
    clearTimeout(this.burstTimer);
    this.burstTimer = setTimeout(() => this.burstOn.set(false), BURST_MS);
  }

  protected like(id: string): void {
    this.react(id, 'liked');
  }

  protected dislike(id: string): void {
    this.react(id, 'disliked');
  }
}
