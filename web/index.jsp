<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:redirect url="${empty sessionScope.currentUser ? '/app/board' : sessionScope.currentUser.home}"/>
