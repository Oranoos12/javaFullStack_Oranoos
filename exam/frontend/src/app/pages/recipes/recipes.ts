import { Component, OnInit, inject, signal } from '@angular/core';
import { FormArray, FormBuilder, FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { environment } from '../../../environments/environment';
import { ALLERGENS, Allergen, Recipe, RecipeRequest } from '../../models/recipe';
import { RecipeStore } from '../../stores/recipe.store';

type IngredientLine = FormGroup<{
  ingredientId: FormControl<number>;
  quantityPerPerson: FormControl<number>;
}>;

@Component({
  selector: 'app-recipes',
  imports: [ReactiveFormsModule, RouterLink],
  templateUrl: './recipes.html'
})
export class Recipes implements OnInit {
  protected readonly store = inject(RecipeStore);
  private readonly fb = inject(FormBuilder);

  protected readonly allergens = ALLERGENS;
  protected readonly editingId = signal<number | null>(null);
  protected readonly savedMessage = signal('');

  protected readonly form = this.fb.nonNullable.group({
    name: ['', Validators.required],
    description: [''],
    prepTimeMinutes: [30, [Validators.required, Validators.min(1)]],
    persons: [2, [Validators.required, Validators.min(1)]],
    week: [environment.currentWeek, Validators.required],
    allergens: [[] as Allergen[]],
    ingredients: this.fb.array<IngredientLine>([])
  });

  protected readonly ingredientForm = this.fb.nonNullable.group({
    name: ['', Validators.required],
    unit: ['g', Validators.required]
  });

  ngOnInit(): void {
    this.store.loadAll();
    this.store.loadIngredients();
    this.addIngredientLine();
  }

  protected get lines(): FormArray<IngredientLine> {
    return this.form.controls.ingredients;
  }

  protected addIngredientLine(ingredientId = 0, quantity = 100): void {
    this.lines.push(this.fb.nonNullable.group({
      ingredientId: [ingredientId, [Validators.required, Validators.min(1)]],
      quantityPerPerson: [quantity, [Validators.required, Validators.min(0.01)]]
    }));
  }

  protected removeIngredientLine(index: number): void {
    this.lines.removeAt(index);
  }

  protected hasAllergen(allergen: Allergen): boolean {
    return this.form.controls.allergens.value.includes(allergen);
  }

  protected toggleAllergen(allergen: Allergen): void {
    const current = this.form.controls.allergens.value;
    if (current.includes(allergen)) {
      this.form.controls.allergens.setValue(current.filter((item) => item !== allergen));
    } else {
      this.form.controls.allergens.setValue([...current, allergen]);
    }
  }

  protected edit(recipe: Recipe): void {
    this.editingId.set(recipe.id);
    this.savedMessage.set('');
    this.form.patchValue({
      name: recipe.name,
      description: recipe.description,
      prepTimeMinutes: recipe.prepTimeMinutes,
      persons: recipe.persons,
      week: recipe.week,
      allergens: recipe.allergens
    });
    this.lines.clear();
    for (const ingredient of recipe.ingredients) {
      this.addIngredientLine(ingredient.ingredientId, ingredient.quantityPerPerson);
    }
  }

  protected newRecipe(): void {
    this.editingId.set(null);
    this.savedMessage.set('');
    this.form.reset();
    this.lines.clear();
    this.addIngredientLine();
  }

  protected save(): void {
    if (this.form.invalid || this.lines.length === 0) {
      this.form.markAllAsTouched();
      return;
    }
    const value = this.form.getRawValue();
    const recipe: RecipeRequest = {
      name: value.name,
      description: value.description,
      prepTimeMinutes: value.prepTimeMinutes,
      persons: value.persons,
      week: value.week,
      allergens: value.allergens,
      ingredients: value.ingredients
    };
    this.store.save({
      id: this.editingId(),
      recipe,
      onSuccess: () => {
        this.newRecipe();
        this.savedMessage.set(`Recept "${recipe.name}" is opgeslagen.`);
      }
    });
  }

  protected createIngredient(): void {
    if (this.ingredientForm.invalid) {
      this.ingredientForm.markAllAsTouched();
      return;
    }
    this.store.createIngredient({
      ...this.ingredientForm.getRawValue(),
      onSuccess: () => this.ingredientForm.reset()
    });
  }
}
