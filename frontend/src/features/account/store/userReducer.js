import { localService } from "../../../shared/utils/localService";
import { USER_LOGIN } from "./UserConstant";


const initialState = {
    userInfo: localService.get(),
};

let userReducer = (state = initialState, { type, payload }) => {
    switch (type) {
        case USER_LOGIN: {
            return { ...state, userInfo: payload };
        }
        default:
            return state;
    }
}

export default userReducer;