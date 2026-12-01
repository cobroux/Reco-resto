import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { COOKING_TOSS_MS } from '../cooking-toss.token';
import { DECK_TEXTS } from '../deck.texts';

/**
 * "En cuisine…" crêpe toss shown on the tablecloth under the current card (FR-017, D21).
 * Decorative: the deck announces the wait to assistive technologies.
 */
@Component({
  selector: 'app-cooking-scene',
  templateUrl: './cooking-scene.component.html',
  styleUrl: './cooking-scene.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class CookingSceneComponent {
  protected readonly texts = DECK_TEXTS;
  /** Duration of one toss, passed to the CSS animation as --toss-ms. */
  protected readonly tossMs = inject(COOKING_TOSS_MS);
}
