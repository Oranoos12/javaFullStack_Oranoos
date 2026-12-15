import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../../environments/environment';
import { Ingredient, Recipe, RecipeRequest } from '../models/recipe';

@Injectable({ providedIn: 'root' })
export class RecipeService {
  private readonly http = inject(HttpClient);
  private readonly recipesUrl = `${environment.apiUrl}/recipes`;
  private readonly ingredientsUrl = `${environment.apiUrl}/ingredients`;

  findByWeek(week: string): Observable<Recipe[]> {
    return this.http.get<Recipe[]>(this.recipesUrl, { params: { week } });
  }

  findAll(): Observable<Recipe[]> {
    return this.http.get<Recipe[]>(this.recipesUrl);
  }

  create(recipe: RecipeRequest): Observable<Recipe> {
    return this.http.post<Recipe>(this.recipesUrl, recipe);
  }

  update(id: number, recipe: RecipeRequest): Observable<Recipe> {
    return this.http.put<Recipe>(`${this.recipesUrl}/${id}`, recipe);
  }

  findIngredients(): Observable<Ingredient[]> {
    return this.http.get<Ingredient[]>(this.ingredientsUrl);
  }

  createIngredient(name: string, unit: string): Observable<Ingredient> {
    return this.http.post<Ingredient>(this.ingredientsUrl, { name, unit });
  }
}
