export interface Slot {
  id: number;
  date: string;
  startTime: string;
  endTime: string;
  capacity: number;
  booked: number;
  freePlaces: number;
}

export interface RunStop {
  orderId: number;
  address: string;
  delivered: boolean;
}

export interface Run {
  id: number;
  slotId: number;
  driverId: string;
  status: 'PLANNED' | 'IN_PROGRESS' | 'DONE';
  stops: RunStop[];
}
