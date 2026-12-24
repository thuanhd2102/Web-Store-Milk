import { USER_LOGIN } from '../constant/UserConstant';


export const setLoginAction = (value) => {
    return {
        type: USER_LOGIN,
        payload: value,
    }
}
