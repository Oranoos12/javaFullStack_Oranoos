export interface StockItem {
  id: number;
  ingredientId: number;
  ingredientName: string;
  unit: string;
  quantityAvailable: number;
  minimumLevel: number;
  low: boolean;
}
