import { USER_LOGIN } from './UserConstant';


export const setLoginAction = (value) => {
    return {
        type: USER_LOGIN,
        payload: value,
    }
}
