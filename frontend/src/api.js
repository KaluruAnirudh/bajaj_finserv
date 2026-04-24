import axios from "axios";

const api = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || "http://localhost:8080/api",
  timeout: 70000
});

export const fetchLeaderboard = async () => {
  const response = await api.get("/leaderboard");
  return response.data;
};

export const submitLeaderboard = async (payload) => {
  const response = await api.post("/submit", payload);
  return response.data;
};
