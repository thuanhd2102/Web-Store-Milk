import { combineReducers } from "redux";
import userReducer from "../../features/account/store/userReducer";

export let rootReducer = combineReducers({userReducer});